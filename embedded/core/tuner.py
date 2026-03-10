"""Service wrapper around the TuningSession for API consumption."""

import threading
from embedded.note_control.string_tuning import TuningSession, create_session


class TunerService:
    def __init__(self):
        self._session: TuningSession = create_session()
        self._lock = threading.Lock()

    def start(self, target_hz: float, string_index: int):
        # Delegate to the session; lock mainly guards future shared resources.
        with self._lock:
            self._session.start(target_hz, string_index)

    def stop(self):
        with self._lock:
            self._session.stop()

    def get_status(self):
        return self._session.get_status()


# Singleton instance used by FastAPI routes
tuner_service = TunerService()

