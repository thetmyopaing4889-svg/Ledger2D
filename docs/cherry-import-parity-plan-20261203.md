# Import review parity — Build 2050

Baseline 8f199f503dd3e3e7ed82754f8df8714547ea6514 on the existing preview branch. No main, Research, Better Data, OCR, permission, background capture or database schema changes.

- Viber: remove footer acknowledgment checkbox and yellow instruction; use explicit final confirmation as acknowledgment, retain existing review/overlap protections and editable rows.
- Messenger: use observed scoped chat title directly; eliminate per-row checkboxes and debug/warning clutter from normal review. Keep menu editing and removal, mixed-chat protections and original chat verification.
- Investigate ordered overlap with exact body and available geometry/sender evidence. Only merge uniquely supported multi-row edge overlap, in either scroll direction; preserve same-text distinct messages, never deduplicate solely by text, and retain unresolved candidates rather than silently discard. No claim of stable IDs or timestamps without device evidence.
- Use one shared confirm action; journal and stale-review guards remain. Keep agent/customer verification in the existing handoff.
- Test repeated capture, forward/backward scrolling, ambiguous overlap, identical distinct messages, multiline and chat mismatch; run CI and verify artifacts. Physical Messenger/Viber test remains required before declaring ready.
