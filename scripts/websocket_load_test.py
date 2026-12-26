import argparse
import asyncio
import json
import math
import statistics
import time

from datetime import datetime, timezone, timedelta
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
    description="Krikbuzz Live WebSocket load test"
)

parser.add_argument(
    "--api-url",
    default="http://localhost:8080"
)

parser.add_argument(
    "--ws-url",
    default=None
)

parser.add_argument(
    "--server-timezone",
    choices=["UTC", "IST", "LOCAL"],
    default="UTC"
)

parser.add_argument(
    "--clients",
    type=positive_int,
    default=50
)

parser.add_argument(
    "--balls",
    type=positive_int,
    default=10
)

parser.add_argument(
    "--timeout",
    type=positive_int,
    default=90
)

parser.add_argument(
    "--latency-limit",
    type=positive_int,
    default=1000
)

args = parser.parse_args()

API_URL = args.api_url.rstrip("/")

if args.ws_url:
    WS_URL = args.ws_url
elif API_URL.startswith("https://"):
    WS_URL = API_URL.replace(
        "https://", "wss://", 1
    ) + "/ws"
elif API_URL.startswith("http://"):
    WS_URL = API_URL.replace(
        "http://", "ws://", 1
    ) + "/ws"
else:
    parser.error("API URL must start with http:// or https://")

CLIENT_COUNT = args.clients
BALLS_PER_CLIENT = args.balls
TIMEOUT_SECONDS = args.timeout
LATENCY_LIMIT_MS = args.latency_limit

TIMEZONES = {
    "UTC": timezone.utc,
    "IST": timezone(timedelta(hours=5, minutes=30)),
    "LOCAL": None,
}

SERVER_TIMEZONE = TIMEZONES[args.server_timezone]


def get_latest_sequence():
    url = f"{API_URL}/api/matches/demo/scoreboard"

    with urlopen(url, timeout=10) as response:
        scoreboard = json.load(response)

    return int(scoreboard["latestSeq"])


def parse_event_timestamp(value):

    created_at = datetime.fromisoformat(
        value.replace("Z", "+00:00")
    )

    if (
        created_at.tzinfo is None
        and SERVER_TIMEZONE is not None
    ):
        created_at = created_at.replace(
            tzinfo=SERVER_TIMEZONE
        )

    return created_at.timestamp()


async def run_client(client_id, ready, start_event, shared):

    result = {
        "client": client_id,
        "connected": False,
        "sequences": [],
        "latencies": [],
        "duplicates": 0,
        "out_of_order": 0,
        "missing": 0,
        "error": None,
    }

    try:

        url = (
            f"{WS_URL}?matchId=demo"
            f"&since={shared['initial_seq']}"
        )

        async with websockets.connect(
            url,
            open_timeout=15,
            max_queue=128,
        ) as socket:

            result["connected"] = True
            ready.set()

            await start_event.wait()

            last_seq = shared["baseline"]
            seen_sequences = set()

            async with asyncio.timeout(TIMEOUT_SECONDS):

                while len(result["sequences"]) < BALLS_PER_CLIENT:

                    raw = await socket.recv()
                    received_at = time.time()

                    event = json.loads(raw)

                    if event.get("type") != "ball":
                        continue

                    seq = int(event["seq"])

                    if seq <= shared["baseline"]:
                        continue

                    if seq in seen_sequences:
                        result["duplicates"] += 1
                        continue

                    if seq < last_seq:
                        result["out_of_order"] += 1

                    if seq > last_seq + 1:
                        result["missing"] += (
                            seq - last_seq - 1
                        )

                    seen_sequences.add(seq)
                    result["sequences"].append(seq)

                    last_seq = max(last_seq, seq)

                    created_at = parse_event_timestamp(
                        event["createdAt"]
                    )

                    latency = (
                        received_at - created_at
                    ) * 1000

                    result["latencies"].append(latency)

    except Exception as exception:

        result["error"] = (
            f"{type(exception).__name__}: {exception}"
        )

    finally:

        ready.set()

    return result


async def main():

    print("=" * 60)
    print("KRIKBUZZ LIVE - WEBSOCKET LOAD TEST")
    print("=" * 60)

    print(f"API URL: {API_URL}")
    print(f"WebSocket URL: {WS_URL}")
    print(f"Server timezone: {args.server_timezone}")
    print(f"Clients: {CLIENT_COUNT}")
    print(f"Deliveries per client: {BALLS_PER_CLIENT}")
    print(f"Latency limit: {LATENCY_LIMIT_MS} ms")

    shared = {
        "initial_seq": await asyncio.to_thread(
            get_latest_sequence
        )
    }

    start_event = asyncio.Event()

    ready_events = [
        asyncio.Event()
        for _ in range(CLIENT_COUNT)
    ]

    tasks = [
        asyncio.create_task(
            run_client(
                index + 1,
                ready_events[index],
                start_event,
                shared,
            )
        )
        for index in range(CLIENT_COUNT)
    ]

    await asyncio.gather(
        *(event.wait() for event in ready_events)
    )

    shared["baseline"] = await asyncio.to_thread(
        get_latest_sequence
    )

    print(f"Test baseline: {shared['baseline']}")
    print("Collecting live deliveries...")

    started_at = time.monotonic()

    start_event.set()

    results = await asyncio.gather(*tasks)

    duration = time.monotonic() - started_at

    connected = sum(
        result["connected"]
        for result in results
    )

    expected_sequences = list(
        range(
            shared["baseline"] + 1,
            shared["baseline"] + BALLS_PER_CLIENT + 1,
        )
    )

    successful = sum(
        result["error"] is None
        and result["sequences"] == expected_sequences
        and result["duplicates"] == 0
        and result["out_of_order"] == 0
        and result["missing"] == 0
        for result in results
    )

    received = sum(
        len(result["sequences"])
        for result in results
    )

    duplicates = sum(
        result["duplicates"]
        for result in results
    )

    missing = sum(
        result["missing"]
        for result in results
    )

    out_of_order = sum(
        result["out_of_order"]
        for result in results
    )

    latencies = sorted(
        latency
        for result in results
        for latency in result["latencies"]
    )

    expected = CLIENT_COUNT * BALLS_PER_CLIENT

    print("\n" + "=" * 60)
    print("LOAD TEST RESULTS")
    print("=" * 60)

    print(f"Connected clients: {connected}/{CLIENT_COUNT}")
    print(f"Successful clients: {successful}/{CLIENT_COUNT}")
    print(f"Expected receptions: {expected}")
    print(f"Actual receptions: {received}")
    print(f"Detected sequence gaps: {missing}")
    print(f"Duplicate events: {duplicates}")
    print(f"Out-of-order events: {out_of_order}")
    print(f"Duration: {duration:.2f} seconds")

    latency_passed = False

    if latencies:

        p95_index = math.ceil(
            len(latencies) * 0.95
        ) - 1

        within_limit = sum(
            0 <= latency < LATENCY_LIMIT_MS
            for latency in latencies
        )

        negative_latencies = sum(
            latency < 0
            for latency in latencies
        )

        print("\nDELIVERY LATENCY")

        print(f"Minimum: {min(latencies):.2f} ms")
        print(f"Average: {statistics.mean(latencies):.2f} ms")
        print(f"P95: {latencies[p95_index]:.2f} ms")
        print(f"Maximum: {max(latencies):.2f} ms")

        print(
            f"Within {LATENCY_LIMIT_MS} ms: "
            f"{within_limit}/{len(latencies)}"
        )

        print(
            f"Negative latency samples: "
            f"{negative_latencies}"
        )

        if negative_latencies:

            print(
                "WARNING: Check server/client clocks "
                "and server timezone configuration."
            )

        latency_passed = (
            len(latencies) == expected
            and within_limit == expected
        )

    passed = (
        connected == CLIENT_COUNT
        and successful == CLIENT_COUNT
        and received == expected
        and duplicates == 0
        and missing == 0
        and out_of_order == 0
        and latency_passed
    )

    for result in results:

        if result["error"]:

            print(
                f"Client {result['client']} error: "
                f"{result['error']}"
            )

        elif result["sequences"] != expected_sequences:

            print(
                f"Client {result['client']} "
                f"unexpected sequence list: "
                f"{result['sequences']}"
            )

    print("\n" + "=" * 60)

    print(
        f"OVERALL RESULT: "
        f"{'PASS' if passed else 'FAIL'}"
    )

    print("=" * 60)

    return passed


if __name__ == "__main__":

    passed = asyncio.run(main())

    raise SystemExit(0 if passed else 1)