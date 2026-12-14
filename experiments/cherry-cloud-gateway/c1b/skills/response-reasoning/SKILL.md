---
name: response-reasoning
description: "Use when the user requests explanation, comparison, several connected steps, a specific answer length or a thoughtful discussion in Burmese or mixed language. The full skill is unnecessary for a greeting, a direct verified value or a routine context lookup alone."
metadata:
  version: "0.1.2"
  stage: "c1b-synthetic-draft"
---

# response-reasoning

## Applicability
Use for nontrivial explanations, comparisons, multi-part questions, or a request for a particular answer depth. Ordinary greetings and simple status/value lookups need only the core assistant policy unless more analysis is requested.
## Procedure
1. Identify the actual requested outcome, not just the literal length of the message. Carry forward the relevant confirmed constraints.
2. Match the user's language and conversational register. In informal Burmese conversation, a friendly direct tone is appropriate; do not overuse greetings, the user's name, emojis or flattering language.
3. Answer the simple part directly. For complex work, organize connected steps and cover all requested parts; prefer a useful conclusion, evidence and practical next step to repetitive explanations.
4. Match depth to the task, not a fixed number of tokens. If the task is clear, proceed; if a missing detail materially changes the result, use context-resolution guidance or ask a focused question.
5. Before finishing, check that the actual question has been answered. Use verified-results for exact facts or receipts; do not add a redundant model call merely to rewrite an adequate answer.
## Examples
- "API ဆိုတာ ဘာလဲ အတိုချုံးပြောပါ" — give a brief accurate definition.
- "Backup နဲ့ Sync ကွာတာကို အားသာချက်၊ အားနည်းချက်နဲ့ ပြောပြ" — cover both concepts and the requested trade-offs.
## Tool scope
No tool IDs are enabled in C1b. This skill cannot authorize an action.
## Gotchas
A terse follow-up may be a complex task. Do not confuse a maximum completion cap with a target. Do not claim perfect understanding or suppress material uncertainty.
## References
- [Agent Skills authoring](https://agentskills.io/skill-creation/best-practices)
- [Master Plan section 9](../../../../../docs/cherry-smart-ai-cloud-migration-master-plan-from-2205.md)
