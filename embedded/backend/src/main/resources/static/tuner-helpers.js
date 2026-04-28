/**
 * Pure helpers shared by the Santana tuner dashboard.
 *
 * The tuner UI lives inside an IIFE in index.html so that none of its private
 * state leaks onto the global window object. That works for the page itself
 * but makes the logic hard to unit test, because nothing is exported. The
 * pieces that do not need to touch the DOM live here instead, behind a small
 * UMD wrapper, so they can be:
 *   - loaded as a plain <script> tag in the browser (attached to window)
 *   - imported via require() from a Node test runner (no globals required)
 *
 * Anything DOM-dependent (querying elements, setting class names, attaching
 * listeners) stays in index.html and calls into this module.
 */
(function (root, factory) {
    if (typeof module === "object" && module.exports) {
        module.exports = factory();
    } else {
        root.SantanaTunerHelpers = factory();
    }
}(typeof self !== "undefined" ? self : this, function () {
    "use strict";

    /** Twelve-tone equal-tempered chromatic scale, indexed C..B. */
    var NOTES = ["C", "C#", "D", "D#", "E", "F",
                 "F#", "G", "G#", "A", "A#", "B"];

    /** Pre-compiled regex for note strings like "E4", "C#3". One-digit octave only. */
    var NOTE_PATTERN = /^([A-G]#?)(\d)$/;

    /**
     * Convert a note name like "E2" into its fundamental frequency in Hz.
     *
     * Uses the standard A4 = 440 Hz, 12-TET formula:
     *   f = 440 * 2^((midi - 69) / 12)
     * where MIDI 69 = A4. Returns null when the input does not match
     * NOTE_PATTERN so callers can branch on bad input instead of receiving
     * NaN downstream.
     *
     * @param {string} note  human-readable note like "E2" or "C#4"
     * @returns {number|null} frequency rounded to 2 decimals, or null on bad input
     */
    function noteToFrequency(note) {
        if (typeof note !== "string") return null;
        var match = note.match(NOTE_PATTERN);
        if (!match) return null;

        var pitch = match[1];
        var octave = parseInt(match[2], 10);

        var noteIndex = NOTES.indexOf(pitch);
        if (noteIndex === -1) return null;
        var midiNumber = noteIndex + (octave + 1) * 12;
        var frequency = 440 * Math.pow(2, (midiNumber - 69) / 12);
        return parseFloat(frequency.toFixed(2));
    }

    /**
     * Generate a sequence of {@code stepsDown} note names starting at {@code note}
     * and walking downward through the chromatic scale. Used to populate the
     * per-string dropdown in the custom-tuning page.
     *
     * Wraps cleanly across an octave boundary: stepping below C drops the octave
     * number by one and resumes from B.
     *
     * @param {string} note      starting note like "E4"
     * @param {number} stepsDown number of notes to emit (defaults to 4)
     * @returns {string[]}       array of note names; falls back to {@code [note]}
     *                           when the input does not parse
     */
    function generateVariants(note, stepsDown) {
        if (stepsDown === undefined) stepsDown = 4;
        if (typeof note !== "string") return [note];
        var match = note.match(NOTE_PATTERN);
        if (!match) return [note];

        var pitch = match[1];
        var octave = parseInt(match[2], 10);
        var index = NOTES.indexOf(pitch);
        if (index === -1) return [note];

        var result = [];
        for (var i = 0; i < stepsDown; i++) {
            var newIndex = index - i;
            var newOctave = octave;
            if (newIndex < 0) {
                newIndex += 12;
                newOctave -= 1;
            }
            result.push(NOTES[newIndex] + newOctave);
        }
        return result;
    }

    /**
     * Compute the pitch error in cents between a measured frequency and a target.
     *
     * One cent = 1/100 of a semitone, so the standard formula is:
     *   cents = 1200 * log2(current / target)
     * Negative values indicate flat, positive values indicate sharp.
     *
     * Returns null when either input is missing/non-positive, since cents are
     * undefined for log of non-positive numbers and the UI explicitly
     * branches on "no reading yet".
     *
     * @param {number} currentHz measured frequency in Hz
     * @param {number} targetHz  target frequency in Hz
     * @returns {number|null}    cents off, or null when not computable
     */
    function computeCentsOff(currentHz, targetHz) {
        if (typeof currentHz !== "number" || typeof targetHz !== "number") return null;
        if (currentHz <= 0 || targetHz <= 0) return null;
        var cents = 1200 * Math.log(currentHz / targetHz) / Math.LN2;
        if (!isFinite(cents)) return null;
        return cents;
    }

    /**
     * Translate a tuning state snapshot into the small bag of values the UI
     * needs to render the indicator: a CSS class name, the needle position
     * as a percentage, and the user-facing caption.
     *
     * Keeping this pure (no DOM access, no globals) makes it cheap to unit
     * test every branch of the indicator state machine and lets the page
     * code stay a thin DOM-update layer:
     *
     *     var d = deriveTuningIndicator(state);
     *     el.className = "tuner-indicator " + d.indicatorState;
     *     needle.style.left = d.needlePercent + "%";
     *     caption.textContent = d.caption;
     *
     * @param {Object} state  status object as returned by /api/tuning/state
     * @returns {{ indicatorState: string, needlePercent: number, caption: string }}
     */
    function deriveTuningIndicator(state) {
        var indicatorState = "waiting";
        var needlePercent = 50;
        var caption = "Play the string to see tuning direction";

        if (state && state.tuningResult === "waiting_for_signal") {
            caption = "Play the selected string";
        } else if (state && state.tuningResult === "out_of_range") {
            caption = "Detected pitch is out of range";
        }

        if (state && state.currentHz != null && state.targetHz) {
            var cents = computeCentsOff(state.currentHz, state.targetHz);
            if (cents !== null) {
                // Clamp the needle to the visible track [-50, +50] cents so a
                // wildly out-of-tune string does not push the needle off-screen.
                var clamped = Math.max(-50, Math.min(50, cents));
                needlePercent = 50 + clamped;

                if (state.tuningResult === "in_tune" || Math.abs(cents) < 5) {
                    indicatorState = "in-tune";
                    needlePercent = 50;
                    caption = "In tune";
                } else if (state.tuningResult === "flat" || cents < 0) {
                    indicatorState = "flat";
                    caption = "Flat - " + Math.abs(cents).toFixed(1) + " cents low";
                } else if (state.tuningResult === "sharp" || cents > 0) {
                    indicatorState = "sharp";
                    caption = "Sharp - " + Math.abs(cents).toFixed(1) + " cents high";
                }
            }
        }

        return { indicatorState: indicatorState, needlePercent: needlePercent, caption: caption };
    }

    /**
     * Map a tuning lifecycle status (idle / active / error) to the small bag
     * of values the dashboard needs to render the status banner: the CSS
     * modifier class and which buttons should be disabled.
     *
     * @param {string} state    one of "idle", "active", "error"
     * @returns {{ stateClass: string, isTuning: boolean }}
     */
    function deriveTuningButtonState(state) {
        var isTuning = state === "active";
        return {
            stateClass: state,
            isTuning: isTuning
        };
    }

    /**
     * Build the CSS class and label for a single log row's "synced" badge.
     *
     * @param {boolean} synced   true if the log has reached the cloud backend
     * @returns {{ className: string, text: string }}
     */
    function formatSyncBadge(synced) {
        return synced
            ? { className: "synced", text: "Synced" }
            : { className: "pending", text: "Pending" };
    }

    /**
     * Format a log timestamp the way the dashboard expects.
     *
     * Returns an em-dash for missing values so empty cells do not collapse
     * the row height in the table.
     *
     * @param {string|number|Date|null|undefined} createdAt
     * @returns {string} a locale-formatted time, or "—" when missing
     */
    function formatLogTime(createdAt) {
        if (createdAt === null || createdAt === undefined || createdAt === "") {
            return "\u2014";
        }
        var d = createdAt instanceof Date ? createdAt : new Date(createdAt);
        if (isNaN(d.getTime())) return "\u2014";
        return d.toLocaleTimeString();
    }

    /**
     * Render the full HTML for the log history table. Returns a placeholder
     * paragraph for the empty-list case so the caller does not need a
     * separate branch for "no logs yet".
     *
     * Logs are rendered most-recent-first to match the table's reverse-
     * chronological convention used by the page.
     *
     * @param {Array<Object>} logs  log objects with id/deviceId/message/synced/createdAt
     * @returns {string}            HTML to insert into the log table container
     */
    function renderLogTableHtml(logs) {
        if (!Array.isArray(logs) || logs.length === 0) {
            return '<p style="color:#666; font-size:0.85rem;">No logs yet.</p>';
        }

        var ordered = logs.slice().reverse();

        var rows = ordered.map(function (log) {
            var badge = formatSyncBadge(!!log.synced);
            var time = formatLogTime(log.createdAt);
            return "<tr>"
                + "<td>" + escapeHtml(log.id) + "</td>"
                + "<td>" + escapeHtml(log.deviceId || "") + "</td>"
                + "<td>" + escapeHtml(log.message || "") + "</td>"
                + '<td><span class="sync-badge ' + badge.className + '">' + badge.text + "</span></td>"
                + "<td>" + escapeHtml(time) + "</td>"
                + "</tr>";
        }).join("");

        return '<table class="log-table"><thead><tr>'
             + "<th>ID</th><th>Device</th><th>Message</th><th>Synced</th><th>Time</th>"
             + "</tr></thead><tbody>" + rows + "</tbody></table>";
    }

    /**
     * Minimal HTML escape so log messages containing &lt;, &gt;, &amp;, &#34;
     * cannot break out of their cell or inject markup. Matches what the
     * historical inline implementation produced when fed plain strings.
     *
     * @param {*} value
     * @returns {string}
     */
    function escapeHtml(value) {
        if (value === null || value === undefined) return "";
        return String(value)
            .replace(/&/g, "&amp;")
            .replace(/</g, "&lt;")
            .replace(/>/g, "&gt;")
            .replace(/"/g, "&quot;")
            .replace(/'/g, "&#39;");
    }

    return {
        NOTES: NOTES,
        noteToFrequency: noteToFrequency,
        generateVariants: generateVariants,
        computeCentsOff: computeCentsOff,
        deriveTuningIndicator: deriveTuningIndicator,
        deriveTuningButtonState: deriveTuningButtonState,
        formatSyncBadge: formatSyncBadge,
        formatLogTime: formatLogTime,
        renderLogTableHtml: renderLogTableHtml,
        escapeHtml: escapeHtml
    };
}));
