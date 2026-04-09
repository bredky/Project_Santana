curl -X POST http://localhost:8080/api/logs/sync \
  -H "Content-Type: application/json" \
  -d '{
    "deviceId": "pi-002",
    "message": "test log from device"
  }'

ssh -L 9090:localhost:8080 kyran@128.105.37.145

curl -X POST http://localhost:9090/api/logs/sync \
  -H "Content-Type: application/json" \
  -d '{"deviceId": "pi-1", "message": "test from ssh tunnel"}'

  curl -X POST http://128.105.37.145:8080/api/logs/sync \
  -H "Content-Type: application/json" \
  -d '{"deviceId": "pi-1", "message": "test from laptop"}'


  docker exec -it santana-db mysql -u root -prootpass santana -e "SELECT * FROM device_log;"