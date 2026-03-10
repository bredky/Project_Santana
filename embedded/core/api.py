"""FastAPI surface for the embedded tuning core."""

from fastapi import FastAPI, HTTPException
from pydantic import BaseModel, Field

from .tuner import tuner_service

app = FastAPI()


class TuneRequest(BaseModel):
    target_hz: float = Field(..., gt=0, description="Target frequency in Hz")
    string_index: int = Field(
        ..., ge=0, le=5, description="Zero-based string index (0 = high E4)"
    )


@app.get("/")
async def root():
    return {"service": "tuner-core", "status": "ok"}


@app.get("/status")
async def status():
    return tuner_service.get_status()


@app.post("/tune")
async def tune(request: TuneRequest):
    try:
        tuner_service.start(request.target_hz, request.string_index)
    except Exception as exc:  # surfacing as 400 keeps the API predictable
        raise HTTPException(status_code=400, detail=str(exc)) from exc
    return {
        "state": "tuning",
        "target_hz": request.target_hz,
        "string_index": request.string_index,
    }


@app.post("/stop")
async def stop():
    tuner_service.stop()
    return {"state": "idle"}


@app.on_event("shutdown")
async def shutdown_event():
    # Ensure any background session is halted when the server stops.
    tuner_service.stop()
