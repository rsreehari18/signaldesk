import java.nio.file.Path;
import java.util.*;

public class ReplayTest {
    static void check(boolean condition, String issue) {
        if (!condition) throw new AssertionError(issue);
    }

    static void verifyTrial(SignalDesk.Incident incident, SignalDesk.Trial trial, int budget) throws Exception {
        var records = SignalDesk.collect(incident,budget);
        check(trial.context().equals(records),"Context drift for "+incident.title());
        check(trial.inputTokens()>0 && trial.outputTokens()>0 && trial.millis()>0,"Missing inference measurements");
        check(SignalDesk.LABELS.contains(trial.answer().cause()),"Unknown output class");
        check(!trial.answer().explanation().isBlank(),"Missing explanation");
        var replay = SignalDesk.grade(incident,records,trial.answer(),trial.inputTokens(),trial.outputTokens(),trial.millis());
        check(replay.equals(trial),"Score drift");
        var request = SignalDesk.JSON.valueToTree(SignalDesk.request(records));
        String payload = request.at("/messages/1/content").asText();
        check(payload.equals(SignalDesk.JSON.writeValueAsString(records)),"Unexpected context fields");
        check(!payload.contains(incident.title()),"Case title leaked");
        check(!payload.contains("expected") && !payload.contains("support\""),"Label leaked");
    }

    public static void main(String[] args) throws Exception {
        var json = SignalDesk.JSON;
        var cases = json.readValue(Path.of("incidents.json").toFile(), SignalDesk.Incident[].class);
        var report = json.readTree(Path.of("docs/report.json").toFile());
        check(report.path("model").asText().equals(SignalDesk.MODEL),"Model drift");
        check(report.path("policy").asText().equals(SignalDesk.POLICY),"Prompt drift");
        var pairs = json.treeToValue(report.required("results"),SignalDesk.Comparison[].class);
        check(pairs.length==cases.length && cases.length>=8,"Incomplete replay");

        Map<String,Integer> labels = new TreeMap<>();
        for(int i=0; i<cases.length; i++){
            var incident = cases[i];
            var pair = pairs[i];
            check(pair.incident().equals(incident),"Fixture mismatch");
            labels.merge(incident.expected(),1,Integer::sum);
            verifyTrial(incident,pair.baseline(),1);
            verifyTrial(incident,pair.enriched(),4);
            check(pair.enriched().context().stream().map(SignalDesk.Observation::id).toList()
                .equals(List.of("A","M","L","D")),"Stale or unrelated data included");
        }
        for(String label : SignalDesk.LABELS) check(labels.getOrDefault(label,0)>=2,"Missing class "+label);

        var test = cases[0];
        var context = SignalDesk.collect(test,4);
        for(String citation : List.of("A","M","L","D","NONE","invented")){
            for(String cause : SignalDesk.LABELS){
                var answer = new SignalDesk.Answer(cause,citation,"test");
                var result = SignalDesk.grade(test,context,answer,1,1,1);
                boolean ok = cause.equals("pool") && Set.of("M","L").contains(citation);
                check(result.supported()==ok,"Incorrect citation check");
                check(!SignalDesk.grade(test,context.subList(0,1),answer,1,1,1).supported(),"Invisible evidence");
            }
        }
        var empty = cases[3];
        var abstain = new SignalDesk.Answer("unknown","NONE","insufficient evidence");
        check(SignalDesk.grade(empty,SignalDesk.collect(empty,1),abstain,1,1,1).supported(),"Valid abstention rejected");
        var observations = List.of(
            new SignalDesk.Observation("old","metrics",15,"checkout","old"),
            new SignalDesk.Observation("new","metrics",0,"checkout","new"),
            new SignalDesk.Observation("future","logs",-1,"checkout","future"),
            new SignalDesk.Observation("big","deploys",1,"checkout","x".repeat(241)));
        var edge = new SignalDesk.Incident("edge","x",observations,"unknown",List.of());
        check(SignalDesk.collect(edge,4).stream().map(SignalDesk.Observation::id).toList()
            .equals(List.of("A","new")),"Freshness or size limit failed");
        var example = java.nio.file.Files.readString(Path.of("snapshot.json"));
        check(SignalDesk.collect(Triage.parse(example.getBytes()),4).size()==4,"Snapshot failed");
        try {
            Triage.parse(example.replace("M1","L1").getBytes());
            throw new AssertionError("Duplicate citation accepted");
        } catch (IllegalArgumentException expected) {
            check(expected.getMessage().contains("duplicate"),"Unexpected validation error");
        }
        System.out.println("Verified both arms of all incidents, citation rules and context boundaries.");
    }
}
