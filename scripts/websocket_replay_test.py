
import argparse
import asyncio
import json
import time

from urllib.request import urlopen

import websockets


def positive_int(value):
    number = int(value)

    if number <= 0:
        raise argparse.ArgumentTypeError(
            "Value must be greater than zero"
        )

    return number


parser = argparse.ArgumentParser(
    description="Krikbuzz Live WebSocket reconnection and replay test"
)

parser.add_argument(
    "--api-url",
    default="http://localhost:8080"
)

parser.add_argument(
    "--offline-seconds",
    type=positive_int,
    default=15
)

parser.add_argument(
    "--timeout",
    type=positive_int,
    default=60
)

parser.add_argument(
    "--live-balls",
    type=positive_int,
    default=3
)

args = parser.parse_args()

API_URL = args.api_url.rstrip("/")

if API_URL.startswith("https://"):
    WS_URL = API_URL.replace(
        "https://", "wss://", 1
    ) + "/ws"

elif API_URL.startswith("http://"):
    WS_URL = API_URL.replace(
        "http://", "ws://", 1
    ) + "/ws"

else:
    parser.error(
        "API URL must start with http:// or https://"
    )

MATCH_ID = "demo"


def get_json(path):

    with urlopen(
        f"{API_URL}{path}",
        timeout=15
    ) as response:

        return json.load(response)


def get_latest_sequence():

    scoreboard = get_json(
        f"/api/matches/{MATCH_ID}/scoreboard"
    )

    return int(scoreboard["latestSeq"])


def get_missed_sequences(since):

    payload = get_json(
        f"/api/matches/{MATCH_ID}/balls?since={since}"
    )

    balls = payload["balls"]

    return [
        int(ball["seq"])
        for ball in balls
    ]


def websocket_url(since):

    return (
        f"{WS_URL}?matchId={MATCH_ID}"
        f"&since={since}"
    )


async def receive_ball(socket):

    while True:

        raw = await socket.recv()

        event = json.loads(raw)

        if event.get("type") == "ball":
            return event


async def main():

    print("=" * 60)
    print("KRIKBUZZ LIVE - WEBSOCKET REPLAY TEST")
    print("=" * 60)

    print(f"API URL: {API_URL}")
    print(f"WebSocket URL: {WS_URL}")
    print(f"Match: {MATCH_ID}")
    print(f"Offline duration: {args.offline_seconds}s")
    print(f"Live continuation balls: {args.live_balls}")

    # Phase 1: Establish an actual WebSocket connection.

    baseline = await asyncio.to_thread(
        get_latest_sequence
    )

    print("\nPHASE 1 - INITIAL CONNECTION")
    print(f"Initial baseline: {baseline}")

    async with websockets.connect(
        websocket_url(baseline),
        open_timeout=15,
        max_queue=128
    ) as socket:

        print("Initial WebSocket connected")

        connected_baseline = await asyncio.to_thread(
            get_latest_sequence
        )

        async with asyncio.timeout(args.timeout):

            while True:

                event = await receive_ball(socket)

                last_received = int(event["seq"])

                if last_received > connected_baseline:
                    break

        print(
            f"Initial live delivery received: "
            f"{last_received}"
        )

    print("Initial WebSocket disconnected")

    # Phase 2: Remain offline while the simulator runs.

    print("\nPHASE 2 - OFFLINE PERIOD")

    offline_started = time.monotonic()

    await asyncio.sleep(args.offline_seconds)

    offline_duration = (
        time.monotonic() - offline_started
    )

    print(
        f"Offline duration: "
        f"{offline_duration:.2f}s"
    )

    expected_replay = await asyncio.to_thread(
        get_missed_sequences,
        last_received
    )

    print(
        f"Expected missed sequences: "
        f"{expected_replay}"
    )

    print(
        f"Missed deliveries: "
        f"{len(expected_replay)}"
    )

    if not expected_replay:

        print("FAIL: No deliveries accumulated while offline")

        return False

    expected_contiguous = list(
        range(
            last_received + 1,
            expected_replay[-1] + 1
        )
    )

    if expected_replay != expected_contiguous:

        print(
            "FAIL: REST replay history contains "
            "missing, duplicate or unordered sequences"
        )

        return False

    # Phase 3: Reconnect using the last received sequence.

    print("\nPHASE 3 - RECONNECTION AND REPLAY")

    replayed = []
    continuation = []

    seen = set()

    duplicates = 0
    missing = 0
    out_of_order = 0

    previous_seq = last_received

    replay_boundary = expected_replay[-1]

    replay_duration_ms = None

    reconnect_started = time.monotonic()

    async with websockets.connect(
        websocket_url(last_received),
        open_timeout=15,
        max_queue=128
    ) as socket:

        print("Reconnection successful")

        async with asyncio.timeout(args.timeout):

            while len(replayed) < len(expected_replay):

                event = await receive_ball(socket)

                seq = int(event["seq"])

                if seq in seen:

                    duplicates += 1
                    continue

                if seq <= previous_seq:
                    out_of_order += 1

                if seq > previous_seq + 1:

                    missing += (
                        seq - previous_seq - 1
                    )

                seen.add(seq)

                previous_seq = max(
                    previous_seq,
                    seq
                )

                replayed.append(seq)

                print(f"Replayed sequence: {seq}")

                if seq > replay_boundary:

                    print(
                        "FAIL: Delivery beyond replay boundary "
                        "arrived before expected replay completed"
                    )

                    return False

            replay_duration_ms = (
                time.monotonic() - reconnect_started
            ) * 1000

            if replayed != expected_replay:

                print("FAIL: Replay sequence mismatch")

                return False

            print(
                f"Replay completed in "
                f"{replay_duration_ms:.2f} ms"
            )

            # Phase 4: Drain any additional deliveries that
            # accumulated during the reconnect handshake.
            #
            # Take a fresh REST snapshot while connected.
            # Deliveries beyond this boundary demonstrate
            # continued live delivery, not just old replay.

            print("\nPHASE 4 - LIVE CONTINUATION")

            live_boundary = await asyncio.to_thread(
                get_latest_sequence
            )

            print(
                f"Live verification boundary: "
                f"{live_boundary}"
            )

            while len(continuation) < args.live_balls:

                event = await receive_ball(socket)

                seq = int(event["seq"])

                if seq in seen:

                    duplicates += 1
                    continue

                if seq <= previous_seq:
                    out_of_order += 1

                if seq > previous_seq + 1:

                    missing += (
                        seq - previous_seq - 1
                    )

                seen.add(seq)

                previous_seq = max(
                    previous_seq,
                    seq
                )

                if seq <= live_boundary:

                    print(
                        f"Additional catch-up delivery: {seq}"
                    )

                    continue

                continuation.append(seq)

                print(f"New live delivery: {seq}")

    # Phase 5: Validate the complete result.

    replay_correct = (
        replayed == expected_replay
    )

    expected_live = list(
        range(
            live_boundary + 1,
            live_boundary + args.live_balls + 1
        )
    )

    live_correct = (
        continuation == expected_live
    )

    passed = (
        replay_correct
        and live_correct
        and duplicates == 0
        and missing == 0
        and out_of_order == 0
    )

    print("\n" + "=" * 60)
    print("REPLAY TEST RESULTS")
    print("=" * 60)

    print(f"Last received before disconnect: {last_received}")
    print(f"Offline duration: {offline_duration:.2f}s")
    print(f"Expected missed deliveries: {len(expected_replay)}")
    print(f"Recovered missed deliveries: {len(replayed)}")
    print(f"Expected replay: {expected_replay}")
    print(f"Actual replay: {replayed}")
    print(f"Replay ordering correct: {replay_correct}")
    print(f"Replay duration: {replay_duration_ms:.2f} ms")
    print(f"Live verification boundary: {live_boundary}")
    print(f"Expected live continuation: {expected_live}")
    print(f"Actual live continuation: {continuation}")
    print(f"Live continuation correct: {live_correct}")
    print(f"Duplicate events: {duplicates}")
    print(f"Sequence gaps: {missing}")
    print(f"Out-of-order events: {out_of_order}")

    print("\n" + "=" * 60)

    print(
        f"OVERALL RESULT: "
        f"{'PASS' if passed else 'FAIL'}"
    )

    print("=" * 60)

    return passed


if __name__ == "__main__":

    try:

        passed = asyncio.run(main())

    except Exception as exception:

        print(
            f"\nTEST ERROR: "
            f"{type(exception).__name__}: {exception}"
        )

        print("OVERALL RESULT: FAIL")

        passed = False

    raise SystemExit(0 if passed else 1)
