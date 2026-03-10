# start tuning A string to the 4th index, A2 string
curl -X POST http://localhost:8001/tune \
  -H "Content-Type: application/json" \
  -d '{"target_hz":110,"string_index":4}'

# poll status
curl http://localhost:8001/status

# stop
curl -X POST http://localhost:8001/stop

# start from root
PYTHONPATH=.. AUDIO_DEVICE_INDEX=3 uvicorn embedded.core.api:app --reload --port 8001