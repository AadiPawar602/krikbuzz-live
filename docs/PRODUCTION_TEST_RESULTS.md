# Krikbuzz Live — Production Test Results

**Test date:** December 27, 2026

**Repository commit at testing:** a752c83

**Environment:** Deployed production application

- Frontend: https://krikbuzz-frontend-6zt8.onrender.com/
- Backend: https://krikbuzz-live-dul9.onrender.com
- Match code: demo

## 1. Production WebSocket Load Test

### Execution Command

```powershell
python .\scripts\websocket_load_test.py --api-url https://krikbuzz-live-dul9.onrender.com --server-timezone UTC --clients 50 --balls 10 --timeout 90 --latency-limit 1000 --clock-calibration --clock-samples 10
```

### Results

| Metric                    |        Result |
| ------------------------- | ------------: |
| Connected clients         |         50/50 |
| Successful clients        |         50/50 |
| Expected receptions       |           500 |
| Actual receptions         |           500 |
| Detected sequence gaps    |             0 |
| Duplicate events          |             0 |
| Out-of-order events       |             0 |
| Test duration             | 24.18 seconds |
| Initial sequence baseline |          8744 |

### Clock-Calibrated Delivery Latency

| Metric                           |    Result |
| -------------------------------- | --------: |
| Minimum latency                  |  92.35 ms |
| Average latency                  | 113.32 ms |
| P95 latency                      | 174.63 ms |
| Maximum latency                  | 329.46 ms |
| Maximum conservative upper bound | 392.84 ms |
| Within 1000 ms by upper bound    |   500/500 |
| Physically plausible samples     |   500/500 |
| Negative corrected estimates     |         0 |

**Overall result: PASS**

### Clock Calibration Details

- Pre-test estimated clock offset: +439.88 ms
- Pre-test uncertainty: +/-55.50 ms
- Post-test estimated clock offset: +434.14 ms
- Post-test uncertainty: +/-51.80 ms
- Combined estimated offset: +437.01 ms
- Offset envelope: [+377.33, +500.39] ms
- Calibration intervals overlap: True
- Client wall/monotonic change: 0.00 ms

Raw latency measurements were negative because the client and server clocks differed.

The test therefore used server clock calibration before and after event collection.

All 500 receptions satisfied the one-second latency requirement using the conservative calibrated upper bound.

These bounds assume stable server/client clocks and the same backend clock for delivery timestamps and calibration.

## 2. Production WebSocket Replay Test

### Execution Command

```powershell
python .\scripts\websocket_replay_test.py --api-url https://krikbuzz-live-dul9.onrender.com --offline-seconds 15 --timeout 90 --live-balls 5
```

### Results

| Metric                          |        Result |
| ------------------------------- | ------------: |
| Initial baseline                |          8801 |
| Last received before disconnect |          8802 |
| Offline duration                | 15.00 seconds |
| Expected missed deliveries      |             6 |
| Recovered missed deliveries     |             6 |
| Replay ordering correct         |          True |
| Replay duration                 |     492.16 ms |
| Live continuation correct       |          True |
| Duplicate events                |             0 |
| Sequence gaps                   |             0 |
| Out-of-order events             |             0 |

### Expected Replay

```text
8803, 8804, 8805, 8806, 8807, 8808
```

### Actual Replay

```text
8803, 8804, 8805, 8806, 8807, 8808
```

### Expected Live Continuation

```text
8809, 8810, 8811, 8812, 8813
```

### Actual Live Continuation

```text
8809, 8810, 8811, 8812, 8813
```

**Overall result: PASS**

The production server recovered all six missed deliveries in ascending sequence order and continued streaming five subsequent live deliveries without gaps, duplicates or ordering errors.

## 3. Acceptance Criteria Summary

| Acceptance Criterion                        | Observed Result                   | Status |
| ------------------------------------------- | --------------------------------- | ------ |
| 50 concurrent WebSocket clients             | 50/50                             | PASS   |
| All expected delivery receptions            | 500/500                           | PASS   |
| Delivery latency within one second          | 500/500 by calibrated upper bound | PASS   |
| No sequence gaps during load test           | 0                                 | PASS   |
| No duplicate deliveries during load test    | 0                                 | PASS   |
| No out-of-order deliveries during load test | 0                                 | PASS   |
| Reconnect after 15-second interruption      | Successful                        | PASS   |
| Recover all missed deliveries               | 6/6                               | PASS   |
| Replay in correct sequence order            | Correct                           | PASS   |
| Continue receiving live deliveries          | 5/5                               | PASS   |
| No duplicate or missing replay events       | 0                                 | PASS   |

## 4. Conclusion

Both production WebSocket tests completed successfully.

The observed results demonstrate:

- Successful concurrent streaming to 50 clients.
- Complete delivery reception during the measured test.
- Calibrated delivery latency below the one-second requirement.
- Successful recovery after a temporary disconnection.
- Correct ordering of replayed and subsequent live deliveries.

## 5. Test Limitations

These results represent specific test runs against the deployed application.

They do not establish:

- Capacity for 100,000 concurrent users.
- Guaranteed latency under every network condition.
- Distributed exactly-once delivery.
- Uninterrupted availability through January 31.
- Performance during hosting cold starts or provider outages.

The current deployment uses single-instance infrastructure with free-tier resource constraints.

Further load testing, distributed infrastructure and monitoring would be required for larger-scale production operation.
