"""Service wrapper around the TuningSession for API consumption.

Bridges the FastAPI surface in ``embedded.core.api`` to the lower-level
``TuningSession`` defined in ``embedded.note_control.string_tuning``. A
single :class:`TunerService` instance is created at import time and reused
by every request, so the underlying session and its worker thread persist
across HTTP calls.
"""

import threading

from embedded.note_control.string_tuning import TuningSession, create_session


class TunerService:
    """Thread-safe facade over a single :class:`TuningSession`.

    The FastAPI layer must never call into ``TuningSession`` directly. This
    class owns the session, serializes lifecycle commands behind a lock, and
    exposes only the small surface the API needs (start, stop, status). The
    lock guards the call sequence — not the session's internal state, which
    has its own finer-grained locking — but it keeps two simultaneous
    requests from interleaving start/stop/start in unexpected ways.
    """

    def __init__(self):
        """Construct the service with a fresh session in its default mode.

        The session's hardware mode is resolved from environment variables
        (TUNING_MODE, MOCK_HARDWARE, MOCK_MOTOR) inside ``create_session``,
        so the service has no hard dependency on a Pi or audio device.
        """
        self._session: TuningSession = create_session()
        self._lock = threading.Lock()

    def start(self, target_hz: float, string_index: int):
        """Start tuning ``string_index`` toward ``target_hz``.

        Delegates to :meth:`TuningSession.start`. The lock mainly guards
        future shared resources — the session itself already serializes
        lifecycle transitions internally.

        Args:
            target_hz: Desired fundamental frequency in Hz.
            string_index: Zero-based string index (0 = high E4, 5 = low E2).
        """
        with self._lock:
            self._session.start(target_hz, string_index)

    def stop(self):
        """Stop the active tuning session and return the session to idle."""
        with self._lock:
            self._session.stop()

    def get_status(self):
        """Return the current session state as a JSON-friendly ``dict``.

        See :meth:`TuningSession.get_status` for the full schema. Not guarded
        by ``self._lock`` so a slow start()/stop() cannot block status polls.
        """
        return self._session.get_status()


tuner_service = TunerService()
"""Module-level singleton consumed by the FastAPI routes in :mod:`embedded.core.api`."""
