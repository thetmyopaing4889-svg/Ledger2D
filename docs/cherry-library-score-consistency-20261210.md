# Cherry Library score consistency — 2026-12-10
- Shared Better Data period preference (10/20) is persisted and read by the rules library.
- Draw and cut scores follow the same latest confirmed draw window. Birth-lifetime and weekly evidence remains complete; older evidence remains accessible in History.
- Ranking compares the 95% Wilson lower bound first, then sample size and hit rate. Independent components are never added together; small samples are naturally penalized.
- The same evidence selector is used for score display in normal rule books and the success shelf. A zero score is shown only with a real denominator; no 0/0 is fabricated.
- Rules without any historical evidence keep their source title and show a muted “မှတ်တမ်းမရှိသေး” label. If older draw evidence exists outside the selected window, the row explains that no record exists in the selected period and retains the History action.
- Record-only Math/unmapped Better Data entries enter the ranking before sorting rather than being appended after canonical entries.
- Source text/assets, discovery engine, capture and result persistence are unchanged.