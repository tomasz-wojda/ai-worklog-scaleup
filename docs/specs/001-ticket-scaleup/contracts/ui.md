# Contract: User Interface

Stack: Bulma 1.x, htmx 2.x with the SSE extension, Bootstrap Icons. All files vendored under `src/main/resources/public/vendor/` with `SHA256SUMS`. System font stack only.

## Palette (light, default)

| Role | Value |
|---|---|
| Page background | `#eef1f4` |
| Card / panel | `#ffffff` |
| Main text | `#1f2328` |
| Secondary text | `#57606a` |
| Borders | `#d8dee4` |
| Accent (links, buttons, focus) | `#1f6feb` |
| Selected row, hover, change highlight | `#e7f1fb` |
| Critical decision band | `#dbeafe` with a `#1f6feb` left border |
| Status ok / waiting / blocked | `#2e7d32` / `#b26a00` / `#c62828`, always with an icon and a word |

Mapped to `--bulma-*` CSS variables in one local stylesheet. A dark theme is optional (manual switch; follows `prefers-color-scheme` only if the user enables it). Contrast must pass WCAG AA; verify on the real page.

## Type and layout

- Base 15 px, line height 1.5, sizes in `rem`.
- Summary line length at most about 75 characters.
- Ticket keys and numbers: tabular figures or monospace.
- One screen, one scroll. Sections can collapse; the state is kept in `localStorage` (per browser, optional).

## Section order

1. Critical decision path
2. Approval inbox
3. Active lanes
4. Tier 1: assigned, not started
5. Tier 2: backlog (boards 336 and 480)
6. Hygiene

Each lane card shows three lines: status (phase, progress bar, lock holder), STE summary with its STE % and "Remaining 20%" line, and next step. Details open on demand.

## Calm-update rules

- Only the changed fragment is swapped.
- A changed fragment gets a `#e7f1fb` background for 1 s; no flashing; off when `prefers-reduced-motion` is set.
- Stable sort; re-sort only on refresh or at most once per minute (`decisions-order` event).
- Reserved space per fragment; no layout shift.
- No sounds, pop-ups, auto-play or always-running spinners.
- Tab title shows open critical decisions: `(3) Worklog`.

## Keyboard shortcuts

| Key | Action |
|---|---|
| `j` / `k` | Next / previous item |
| `Enter` | Open item |
| `c` | Continue ticket in background |
| `a` | Approve selected inbox items |
| `d` | Answer the selected decision |
| `/` | Search |

## Summary (STE)

The dashboard uses a light grey page, white cards, near-black text and a light-blue accent. Text is 15 px. The page changes only the parts that change, with no jumps and no sounds. Keys give fast control. Open decisions are always at the top.

**Remaining 20% (not STE100):** colour codes, file, variable and key names; the words "palette", "fragment", "vendored" and "contrast"; the tables.

---

Created using Anthropic Claude. Internal only until a person has reviewed and verified it.
