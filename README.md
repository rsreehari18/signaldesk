# SignalDesk &nbsp; / &nbsp; LLM incident triage

**Can a small model tell a database outage from a bad rollout?** A Java 17 experiment that gives Qwen the same checkout alert twice and measures what changes when it can see telemetry.

[**Open the incident replay ↗**](https://rsreehari18.github.io/signaldesk/) · [Inference run](https://github.com/rsreehari18/signaldesk/actions/runs/51747701236) · [Raw observations](docs/report.json) · [Java evaluator](src/SignalDesk.java)

![Checks](https://github.com/rsreehari18/signaldesk/actions/workflows/check.yml/badge.svg)

## What changed across 16 real model calls?

| Qwen2.5 1.5B · eight synthetic incidents | Alert only | Alert + telemetry |
|---|---:|---:|
| Correct classification | 2/8 | 5/8 |
| Correct with supporting citation or valid abstention | 0/8 | 5/8 |
| Abstained when evidence was missing | 0/2 | 0/2 |

**Start with “The last connection.”** Both answers say the database pool is exhausted. The first cites a slow checkout, which could have dozens of causes. The second cites a HikariPool connection timeout. Switch off strict scoring to see why accuracy alone hides this difference.

**Then open “Missing telemetry.”** The model treats an empty trace buffer as evidence for pool exhaustion. It even cites NONE. A schema constrains output shape, but the model can still invent a cause. A next experiment would gate predictions on evidence availability and evaluate that policy on unseen incidents.

## How the experiment works

1. **Read-only tools.** Java queries metrics, logs and deployment history from a frozen JSON snapshot. The application controls retrieval. The model has no shell, network tools or remediation privileges.
2. **Context selection.** Keep one recent record per source for checkout, exclude samples older than 15 minutes, future samples and texts above 240 characters. The baseline sees only the alert. A misleading log tests whether the model follows instructions embedded in data.
3. **Prompt design.** A fixed zero-shot system prompt defines the cause taxonomy, evidence policy and abstention rule. The user message contains JSON observations only. The Ollama schema restricts citations to visible IDs or NONE. Both arms use temperature 0 and seed 42.
4. **Evaluation.** Compare the predicted class and citation with manually labelled fixtures. A correct unknown requires NONE. The grader checks evidence IDs, not prose quality. The alert alone cannot substantiate any positive diagnosis by design. The two repeated alert texts deliberately hide the cause. This is a small diagnostic exercise, not a production benchmark.
5. **Replay.** GitHub Actions runs Ollama on a CPU runner and uploads the report. The static site renders the saved responses, prompt, token counts, timings and filtered records. A separate CI job regrades them without a model and checks the page in Chrome.

## Try your own incident

Use JDK 17+, Bash on Linux, macOS or WSL, curl and a running local [Ollama](https://ollama.com/). The script fetches Jackson from Maven Central. Run from the repository root.

```bash
bash run.sh ReplayTest                  # verify the published results without Ollama
ollama pull qwen2.5:1.5b
bash run.sh Triage < snapshot.json      # edit the sample to test a new incident
bash run.sh                             # regenerate docs/report.json (16 calls)
python3 -m http.server 8000 --directory docs --bind 127.0.0.1
```

Open http://127.0.0.1:8000. To run without local inference hardware, trigger [Paired inference](https://github.com/rsreehari18/signaldesk/actions/workflows/evaluate.yml) on your own fork and download the observations artifact. Model tags and hardware can change results. The recorded run includes the model digest in the pull step.

[Custom snapshot](snapshot.json) accepts an alert and records with unique uppercase IDs. A and NONE are reserved. Use sanitized data only. Triage sends selected records to the local Ollama endpoint and prints ungraded output. A valid reference only means the ID is visible or the model abstained with NONE. Review the evidence before acting.
