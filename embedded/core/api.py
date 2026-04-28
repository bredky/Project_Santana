"""FastAPI surface for the embedded tuning core.

This module exposes the HTTP endpoints that the Java local backend calls to
drive a tuning session. It owns no hardware logic of its own; everything is
delegated to the :data:`tuner_service` singleton from
:mod:`embedded.core.tuner`, which in turn wraps a
:class:`embedded.note_control.string_tuning.TuningSession`.

Endpoints:
    * ``GET /``       — liveness probe
    * ``GET /status`` — snapshot of the active session
    * ``POST /tune``  — start tuning a specific string
    * ``POST /stop``  — stop the active session
"""

from fastapi import FastAPI, HTTPException
from pydantic import BaseModel, Field

from .tuner import tuner_service

app = FastAPI()


class TuneRequest(BaseModel):
    """Request body for ``POST /tune``.

    Validated by Pydantic so malformed input is rejected with a 422 before
    reaching the route handler.
    """

    target_hz: float = Field(..., gt=0, description="Target frequency in Hz")
    string_index: int = Field(
        ..., ge=0, le=5, description="Zero-based string index (0 = high E4)"
    )


@app.get("/")
async def root():
    """Liveness probe used by the Java backend's health checks."""
    return {"service": "tuner-core", "status": "ok"}


@app.get("/status")
async def status():
    """Return the current :class:`TuningSession` snapshot as JSON.

    The Java backend polls this endpoint every two seconds and folds the
    result into the dashboard's ``TuningState``.
    """
    return tuner_service.get_status()


@app.post("/tune")
async def tune(request: TuneRequest):
    """Start tuning ``string_index`` toward ``target_hz``.

    Any error raised by the underlying session (invalid string index,
    hardware initialisation failure, etc.) is surfaced as ``400 Bad
    Request`` rather than ``500`` so the dashboard can render a friendly
    message instead of a stack trace.
    """
    try:
        tuner_service.start(request.target_hz, request.string_index)
    except Exception as exc:
        raise HTTPException(status_code=400, detail=str(exc)) from exc
    return {
        "state": "tuning",
        "target_hz": request.target_hz,
        "string_index": request.string_index,
    }


@app.post("/stop")
async def stop():
    """Stop the active tuning session and return the service to idle."""
    tuner_service.stop()
    return {"state": "idle"}


@app.on_event("shutdown")
async def shutdown_event():
    """Best-effort cleanup so a running session is halted on app shutdown."""
    tuner_service.stop()
