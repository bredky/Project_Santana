# Code Quality Report Insights

*Generated from `gl-code-quality-report.json`, 3/11/26*


---

## Overview

| Metric | Value |
|--------|-------|
| **Total issues** | 253 |
| **Severity** | 209 minor, 44 major |
| **Scope** | All under `embedded/note_control/` (Python) |

---

## Severity & Category Breakdown

- **Minor (83%)** — Mostly style (naming, formatting).
- **Major (17%)** — Bug risk and design issues.
- **Categories**: Style (209), Bug Risk (35), Clarity (9).

---

## Top Issue Types (Pylint)

| Code | Count | Meaning |
|------|-------|---------|
| **C0103** | 108 | Naming (constants, attributes, arguments not UPPER_CASE/camelCase) |
| **C0116** | 37 | Missing docstrings |
| **C0303** | 28 | Trailing whitespace |
| **C0114** | 10 | Missing module docstring |
| **W0613** | 9 | Unused function arguments |
| **C0304** | 7 | Missing final newline |
| **C0115** | 6 | Missing class docstring |
| **W0612** | 5 | Unused variable |
| **W0718** | 4 | Catching too general `Exception` |
| **W0602** | 4 | Using global without assignment |

---

## Files With Most Issues

| File | Issues | Notes |
|------|--------|------|
| `string_tuning.py` | 56 | Highest issue count; broad mix of naming, style, and bug risk |
| `LiveNoteDetection.py` | 28 | Globals, naming, unused args |
| `yin_pitch.py` | 27 | Too many arguments, naming |
| `FreqToNote.py` | 24 | Unused imports, unnecessary `elif` |
| `test_yin.py` | 19 | Unused vars, style |
| `pwm_motor.py` | 19 | Too few public methods, naming |

---

## Major Issues to Prioritize

1. **W0718 – Catching too general `Exception`** (`string_tuning.py` lines 12, 17)  
   - Catch specific exceptions instead of `Exception`.

2. **R0902 – Too many instance attributes** (`string_tuning.py` line 35)  
   - Class has 15 attributes; consider refactoring into smaller classes or grouping.

3. **Global usage** (`live_test.py`, `LiveNoteDetection.py`)  
   - `buffer` and `recent_freqs` used as globals; prefer passing as parameters or returning from functions.

4. **W0622 – Redefining built-in `next`** (`LiveNoteDetection.py` line 48)  
   - Rename the variable to avoid shadowing the built-in.

5. **R0913/R0917 – Too many arguments** (`yin_pitch.py` line 78)  
   - Use a config object or dataclass instead of many positional args.

6. **R0801 – Duplicate code**  
   - `LiveNoteDetection` and `live_test` share similar audio callback logic; extract to a shared module.

7. **TODOs** (`TestFreqToNote.py`)  
   - Two TODOs remain: adjust test cases and add edge-case tests.

---

## Quick Wins

- **C0303** (trailing whitespace): 28 fixes, mostly formatting.
- **C0304** (missing final newline): 7 fixes.
- **C0305** (trailing whitespace before `:`): 3 fixes.
- **Unused imports** (`FreqToNote.py`): `math`, `Optional`, `Tuple` can be removed.
- **R1705** (`FreqToNote.py` line 59): Change `elif` after `return` to `if`.

---

## Summary

- **Style** dominates (108 naming issues, 37 missing docstrings, 28 trailing whitespace).
- **Bug risk** is concentrated in globals, broad exception handling, and unused variables.
- **Design** issues include duplicated code in `LiveNoteDetection`/`live_test` and overly large classes/functions.

**Suggested order:** Fix major bug-risk issues first (globals, exceptions, built-in shadowing), then address the design issues (duplication, refactors), and finally clean up style (naming, docstrings, formatting).
