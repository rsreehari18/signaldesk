import java.io.IOException;
import java.util.*;

// Local stdin adapter. No shell access, automatic remediation or remote model endpoint.
public class Triage {
    record Snapshot(String alert, List<SignalDesk.Observation> records) {}

    static SignalDesk.Incident parse(byte[] bytes) throws IOException {
        if (bytes.length > 65536) throw new IllegalArgumentException("Snapshot exceeds 64 KiB");
        var snapshot = SignalDesk.JSON.readValue(bytes, Snapshot.class);
        if (snapshot.alert()==null || snapshot.alert().isBlank() || snapshot.alert().length()>240)
            throw new IllegalArgumentException("Alert must be 1 to 240 characters");
        Set<String> ids = new HashSet<>(List.of("A","NONE"));
        for(var record : snapshot.records()){
            if (!record.id().matches("[A-Z][A-Z0-9]{0,7}") || !ids.add(record.id()))
                throw new IllegalArgumentException("Invalid, reserved or duplicate observation ID");
            Objects.requireNonNull(record.text(),"Missing observation text");
        }
        return new SignalDesk.Incident("custom",snapshot.alert(),snapshot.records(),"unlabelled",List.of());
    }

    public static void main(String[] args) throws Exception {
        var incident = parse(System.in.readNBytes(65537));
        var trial = SignalDesk.infer(incident,4);
        var output = Map.of("observations",trial.context(),"prediction",trial.answer(),
            "referenceFormatValid",trial.validReference(),"inputTokens",trial.inputTokens(),
            "outputTokens",trial.outputTokens(),"millis",trial.millis());
        SignalDesk.JSON.writerWithDefaultPrettyPrinter().writeValue(System.out, output);
    }
}
