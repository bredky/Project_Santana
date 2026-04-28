/**
 * Unit tests for the pure helpers in
 * `embedded/backend/src/main/resources/static/tuner-helpers.js`.
 *
 * The helpers file is written in UMD form so it can be loaded both by the
 * browser (as a <script> tag) and by Node (via require). Here we use
 * createRequire to pull it in from an ESM test file.
 *
 * No JSDOM is needed for these — every helper is pure data-in/data-out. JSDOM
 * is still listed as a devDependency in the root package.json so future tests
 * that exercise the DOM-touching code in index.html can opt in without a
 * separate install step.
 */

import { test, describe } from "node:test";
import assert from "node:assert/strict";
import { createRequire } from "node:module";

const require = createRequire(import.meta.url);
const Helpers = require("../embedded/backend/src/main/resources/static/tuner-helpers.js");

// ── noteToFrequency ────────────────────────────────────────────────────────

describe("noteToFrequency", () => {
    test("converts standard guitar tuning to expected frequencies", () => {
        // Reference values from a 12-TET pitch chart (A4 = 440 Hz). Allow a
        // small tolerance because the helper rounds to two decimals.
        const cases = [
            ["E2", 82.41],
            ["A2", 110.00],
            ["D3", 146.83],
            ["G3", 196.00],
            ["B3", 246.94],
            ["E4", 329.63],
            ["A4", 440.00],
        ];
        for (const [note, expected] of cases) {
            const actual = Helpers.noteToFrequency(note);
            assert.ok(
                Math.abs(actual - expected) < 0.05,
                `noteToFrequency(${note}) = ${actual}, expected ~${expected}`,
            );
        }
    });

    test("handles sharps", () => {
        // F#4 should be one semitone above F4 (~349.23 → ~369.99 Hz).
        const fSharp = Helpers.noteToFrequency("F#4");
        assert.ok(Math.abs(fSharp - 369.99) < 0.1, `F#4 ≈ ${fSharp}`);
    });

    test("rounds the result to two decimal places", () => {
        // The result should never carry more than two decimals — otherwise
        // the dropdown labels in index.html become unreadable.
        const f = Helpers.noteToFrequency("C4");
        const decimals = (String(f).split(".")[1] || "").length;
        assert.ok(decimals <= 2, `expected ≤2 decimals, got ${f}`);
    });

    test("returns null on malformed input", () => {
        assert.equal(Helpers.noteToFrequency("not-a-note"), null);
        assert.equal(Helpers.noteToFrequency("H4"), null);
        assert.equal(Helpers.noteToFrequency("C"), null);
        assert.equal(Helpers.noteToFrequency(""), null);
        assert.equal(Helpers.noteToFrequency(null), null);
        assert.equal(Helpers.noteToFrequency(undefined), null);
        assert.equal(Helpers.noteToFrequency(440), null);
    });
});

// ── generateVariants ───────────────────────────────────────────────────────

describe("generateVariants", () => {
    test("walks downward through the chromatic scale", () => {
        const variants = Helpers.generateVariants("E4", 4);
        assert.deepEqual(variants, ["E4", "D#4", "D4", "C#4"]);
    });

    test("wraps the octave when stepping past C", () => {
        const variants = Helpers.generateVariants("C4", 4);
        assert.deepEqual(variants, ["C4", "B3", "A#3", "A3"]);
    });

    test("defaults to four variants when stepsDown is omitted", () => {
        const variants = Helpers.generateVariants("E2");
        assert.equal(variants.length, 4);
        assert.equal(variants[0], "E2");
    });

    test("returns the input wrapped in a single-element array on bad input", () => {
        // The dashboard relies on this fallback so the dropdown is never empty.
        assert.deepEqual(Helpers.generateVariants("not-a-note", 3), ["not-a-note"]);
        assert.deepEqual(Helpers.generateVariants(42, 3), [42]);
    });

    test("emits exactly stepsDown variants", () => {
        for (const n of [1, 2, 5, 12]) {
            const variants = Helpers.generateVariants("E4", n);
            assert.equal(variants.length, n);
        }
    });
});

// ── computeCentsOff ────────────────────────────────────────────────────────

describe("computeCentsOff", () => {
    test("returns zero when current matches target", () => {
        assert.equal(Helpers.computeCentsOff(440, 440), 0);
    });

    test("returns +1200 cents when current is one octave above target", () => {
        const cents = Helpers.computeCentsOff(880, 440);
        assert.ok(Math.abs(cents - 1200) < 1e-6, `cents = ${cents}`);
    });

    test("returns -1200 cents when current is one octave below target", () => {
        const cents = Helpers.computeCentsOff(220, 440);
        assert.ok(Math.abs(cents + 1200) < 1e-6, `cents = ${cents}`);
    });

    test("returns +100 cents for a one-semitone-sharp reading", () => {
        // 12-TET semitone ratio = 2^(1/12).
        const cents = Helpers.computeCentsOff(440 * Math.pow(2, 1 / 12), 440);
        assert.ok(Math.abs(cents - 100) < 1e-6, `cents = ${cents}`);
    });

    test("returns null on missing or non-positive inputs", () => {
        assert.equal(Helpers.computeCentsOff(null, 440), null);
        assert.equal(Helpers.computeCentsOff(440, null), null);
        assert.equal(Helpers.computeCentsOff(0, 440), null);
        assert.equal(Helpers.computeCentsOff(440, 0), null);
        assert.equal(Helpers.computeCentsOff(-5, 440), null);
        assert.equal(Helpers.computeCentsOff("440", 440), null);
    });
});

// ── deriveTuningIndicator ──────────────────────────────────────────────────

describe("deriveTuningIndicator", () => {
    test("returns the waiting placeholder for null state", () => {
        const d = Helpers.deriveTuningIndicator(null);
        assert.equal(d.indicatorState, "waiting");
        assert.equal(d.needlePercent, 50);
        assert.match(d.caption, /play the string/i);
    });

    test("shows a 'play the selected string' prompt while waiting for signal", () => {
        const d = Helpers.deriveTuningIndicator({ tuningResult: "waiting_for_signal" });
        assert.equal(d.indicatorState, "waiting");
        assert.equal(d.caption, "Play the selected string");
    });

    test("flags out-of-range pitches with a dedicated caption", () => {
        const d = Helpers.deriveTuningIndicator({ tuningResult: "out_of_range" });
        assert.equal(d.indicatorState, "waiting");
        assert.match(d.caption, /out of range/i);
    });

    test("renders the in-tune state with the needle centered", () => {
        const d = Helpers.deriveTuningIndicator({
            tuningResult: "in_tune",
            currentHz: 110.0,
            targetHz: 110.0,
        });
        assert.equal(d.indicatorState, "in-tune");
        assert.equal(d.needlePercent, 50);
        assert.equal(d.caption, "In tune");
    });

    test("treats any reading within five cents of target as in-tune", () => {
        // Even when the API returns "flat", a tiny error should be surfaced
        // as in-tune so the user sees the green needle.
        const d = Helpers.deriveTuningIndicator({
            tuningResult: "flat",
            currentHz: 110.05,
            targetHz: 110.0,
        });
        assert.equal(d.indicatorState, "in-tune");
        assert.equal(d.needlePercent, 50);
    });

    test("sweeps the needle leftward when flat", () => {
        const d = Helpers.deriveTuningIndicator({
            tuningResult: "flat",
            currentHz: 100.0,
            targetHz: 110.0,
        });
        assert.equal(d.indicatorState, "flat");
        assert.ok(d.needlePercent < 50, `expected <50, got ${d.needlePercent}`);
        assert.match(d.caption, /flat/i);
        assert.match(d.caption, /cents low/i);
    });

    test("sweeps the needle rightward when sharp", () => {
        const d = Helpers.deriveTuningIndicator({
            tuningResult: "sharp",
            currentHz: 120.0,
            targetHz: 110.0,
        });
        assert.equal(d.indicatorState, "sharp");
        assert.ok(d.needlePercent > 50, `expected >50, got ${d.needlePercent}`);
        assert.match(d.caption, /sharp/i);
        assert.match(d.caption, /cents high/i);
    });

    test("clamps the needle to the visible track on extreme errors", () => {
        // Two octaves flat (~-2400 cents) must not push the needle off-screen;
        // it must stop at the leftmost edge of the [-50, +50] cent range.
        const d = Helpers.deriveTuningIndicator({
            tuningResult: "flat",
            currentHz: 100.0,
            targetHz: 400.0,
        });
        assert.equal(d.needlePercent, 0);
    });

    test("infers flat/sharp from cents when tuningResult is unset", () => {
        const flat = Helpers.deriveTuningIndicator({
            tuningResult: undefined,
            currentHz: 100.0,
            targetHz: 110.0,
        });
        assert.equal(flat.indicatorState, "flat");

        const sharp = Helpers.deriveTuningIndicator({
            tuningResult: undefined,
            currentHz: 120.0,
            targetHz: 110.0,
        });
        assert.equal(sharp.indicatorState, "sharp");
    });
});

// ── deriveTuningButtonState ────────────────────────────────────────────────

describe("deriveTuningButtonState", () => {
    test("active state marks isTuning true", () => {
        assert.deepEqual(
            Helpers.deriveTuningButtonState("active"),
            { stateClass: "active", isTuning: true },
        );
    });

    test("idle and error states keep the tune button enabled", () => {
        assert.deepEqual(
            Helpers.deriveTuningButtonState("idle"),
            { stateClass: "idle", isTuning: false },
        );
        assert.deepEqual(
            Helpers.deriveTuningButtonState("error"),
            { stateClass: "error", isTuning: false },
        );
    });
});

// ── formatSyncBadge ────────────────────────────────────────────────────────

describe("formatSyncBadge", () => {
    test("renders synced badge", () => {
        assert.deepEqual(Helpers.formatSyncBadge(true), { className: "synced", text: "Synced" });
    });

    test("renders pending badge", () => {
        assert.deepEqual(Helpers.formatSyncBadge(false), { className: "pending", text: "Pending" });
    });
});

// ── formatLogTime ──────────────────────────────────────────────────────────

describe("formatLogTime", () => {
    test("formats a Date instance via toLocaleTimeString", () => {
        const d = new Date(2026, 3, 28, 9, 30, 0);
        assert.equal(Helpers.formatLogTime(d), d.toLocaleTimeString());
    });

    test("formats an ISO timestamp string", () => {
        const iso = "2026-04-28T14:30:00Z";
        const expected = new Date(iso).toLocaleTimeString();
        assert.equal(Helpers.formatLogTime(iso), expected);
    });

    test("returns an em-dash for missing values", () => {
        assert.equal(Helpers.formatLogTime(null), "\u2014");
        assert.equal(Helpers.formatLogTime(undefined), "\u2014");
        assert.equal(Helpers.formatLogTime(""), "\u2014");
    });

    test("returns an em-dash for unparseable values", () => {
        assert.equal(Helpers.formatLogTime("not-a-date"), "\u2014");
    });
});

// ── escapeHtml ─────────────────────────────────────────────────────────────

describe("escapeHtml", () => {
    test("escapes the five XML special characters", () => {
        assert.equal(
            Helpers.escapeHtml("<script>alert(\"x'y\")</script>"),
            "&lt;script&gt;alert(&quot;x&#39;y&quot;)&lt;/script&gt;",
        );
    });

    test("escapes ampersands", () => {
        assert.equal(Helpers.escapeHtml("Tom & Jerry"), "Tom &amp; Jerry");
    });

    test("returns an empty string for null and undefined", () => {
        assert.equal(Helpers.escapeHtml(null), "");
        assert.equal(Helpers.escapeHtml(undefined), "");
    });

    test("coerces non-string values to strings", () => {
        assert.equal(Helpers.escapeHtml(42), "42");
        assert.equal(Helpers.escapeHtml(true), "true");
    });
});

// ── renderLogTableHtml ─────────────────────────────────────────────────────

describe("renderLogTableHtml", () => {
    test("returns a placeholder paragraph for an empty list", () => {
        const html = Helpers.renderLogTableHtml([]);
        assert.match(html, /<p[^>]*>No logs yet\.<\/p>/);
        assert.doesNotMatch(html, /<table/);
    });

    test("returns a placeholder paragraph for a non-array input", () => {
        assert.match(Helpers.renderLogTableHtml(null), /No logs yet\./);
        assert.match(Helpers.renderLogTableHtml(undefined), /No logs yet\./);
    });

    test("renders the expected header columns when logs are present", () => {
        const html = Helpers.renderLogTableHtml([
            { id: 1, deviceId: "pi-001", message: "boot", synced: true, createdAt: null },
        ]);
        for (const header of ["ID", "Device", "Message", "Synced", "Time"]) {
            assert.ok(html.includes("<th>" + header + "</th>"), `missing header: ${header}`);
        }
    });

    test("renders synced and pending badges with the correct classes", () => {
        const logs = [
            { id: 1, deviceId: "a", message: "x", synced: true, createdAt: null },
            { id: 2, deviceId: "a", message: "y", synced: false, createdAt: null },
        ];
        const html = Helpers.renderLogTableHtml(logs);
        assert.ok(html.includes('class="sync-badge synced">Synced'));
        assert.ok(html.includes('class="sync-badge pending">Pending'));
    });

    test("emits the most recent log first by reversing the input", () => {
        const logs = [
            { id: 1, deviceId: "a", message: "older", synced: true, createdAt: null },
            { id: 2, deviceId: "a", message: "newer", synced: true, createdAt: null },
        ];
        const html = Helpers.renderLogTableHtml(logs);
        assert.ok(html.indexOf("newer") < html.indexOf("older"),
            "expected the newer log to render before the older one");
    });

    test("escapes HTML in log fields so a malicious message cannot inject markup", () => {
        const html = Helpers.renderLogTableHtml([
            {
                id: 1,
                deviceId: "<script>",
                message: "<img src=x>",
                synced: false,
                createdAt: null,
            },
        ]);
        // The literal tags must be escaped.
        assert.ok(html.includes("&lt;script&gt;"));
        assert.ok(html.includes("&lt;img src=x&gt;"));
        // And the unescaped form must NOT appear inside the row body.
        assert.ok(!/<script>/.test(html));
        assert.ok(!/<img src=x>/.test(html));
    });

    test("does not mutate the caller's logs array", () => {
        const logs = [
            { id: 1, deviceId: "a", message: "first", synced: true, createdAt: null },
            { id: 2, deviceId: "a", message: "second", synced: true, createdAt: null },
        ];
        const snapshot = JSON.stringify(logs);
        Helpers.renderLogTableHtml(logs);
        assert.equal(JSON.stringify(logs), snapshot,
            "renderLogTableHtml must not reverse the caller's array in place");
    });
});

// ── exported chromatic scale ───────────────────────────────────────────────

describe("NOTES", () => {
    test("contains exactly the twelve canonical pitch classes in order", () => {
        assert.deepEqual(Helpers.NOTES, [
            "C", "C#", "D", "D#", "E", "F",
            "F#", "G", "G#", "A", "A#", "B",
        ]);
    });
});
