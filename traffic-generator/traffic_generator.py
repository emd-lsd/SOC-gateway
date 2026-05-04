import argparse
import random
import time
from datetime import datetime

import requests


DEFAULT_GATEWAY_URL = "http://localhost:8080"
TPP_CLIENTS = ("client_A", "client_B", "client_C")


def log(level, message):
    timestamp = datetime.now().strftime("%H:%M:%S")
    print(f"{timestamp} [{level}] {message}", flush=True)


def request_account(session, gateway_url, tpp_id, account_id, timeout):
    url = f"{gateway_url.rstrip('/')}/api/v1/accounts/{account_id}"
    headers = {"X-TPP-ID": tpp_id}

    try:
        response = session.get(url, headers=headers, timeout=timeout)
    except requests.RequestException as exc:
        log("ERROR", f"Request from {tpp_id} to account {account_id} failed: {exc}")
        return None

    if response.status_code == 403:
        log("BLOCKED", f"{tpp_id} is blocked by Gateway")
    elif 200 <= response.status_code < 300:
        log("INFO", f"Request from {tpp_id} to account {account_id}: {response.status_code}")
    else:
        log("WARN", f"Request from {tpp_id} to account {account_id}: {response.status_code}")

    return response.status_code


def normal_request(session, gateway_url, timeout):
    tpp_id = random.choice(TPP_CLIENTS)
    account_id = random.randint(1, 20)
    log("INFO", f"Normal request from {tpp_id}")
    request_account(session, gateway_url, tpp_id, account_id, timeout)


def bola_attack(session, gateway_url, timeout, min_requests, max_requests):
    attacker = random.choice(TPP_CLIENTS)
    request_count = random.randint(min_requests, max_requests)
    log("WARNING", f"Initiating BOLA attack from {attacker}: {request_count} requests")

    blocked_count = 0
    for _ in range(request_count):
        account_id = random.randint(1, 1000)
        status_code = request_account(session, gateway_url, attacker, account_id, timeout)
        if status_code == 403:
            blocked_count += 1

    log("WARNING", f"BOLA attack from {attacker} finished; blocked responses: {blocked_count}")


def run(args):
    random.seed(args.seed)
    next_attack_at = time.monotonic() + random.uniform(args.attack_min_interval, args.attack_max_interval)

    log("INFO", f"Traffic generator started; gateway={args.gateway_url}")
    log("INFO", f"TPP pool: {', '.join(TPP_CLIENTS)}")

    completed_cycles = 0
    with requests.Session() as session:
        while args.cycles == 0 or completed_cycles < args.cycles:
            now = time.monotonic()
            if args.enable_attacks and now >= next_attack_at:
                bola_attack(
                    session,
                    args.gateway_url,
                    args.timeout,
                    args.attack_min_requests,
                    args.attack_max_requests,
                )
                next_attack_at = time.monotonic() + random.uniform(
                    args.attack_min_interval,
                    args.attack_max_interval,
                )
            else:
                normal_request(session, args.gateway_url, args.timeout)

            completed_cycles += 1
            if args.cycles != 0 and completed_cycles >= args.cycles:
                break

            time.sleep(random.uniform(args.normal_min_delay, args.normal_max_delay))

    log("INFO", "Traffic generator stopped")


def parse_args():
    parser = argparse.ArgumentParser(
        description="Synthetic Open Banking API traffic generator for the security gateway."
    )
    parser.add_argument("--gateway-url", default=DEFAULT_GATEWAY_URL)
    parser.add_argument("--timeout", type=float, default=3.0)
    parser.add_argument("--cycles", type=int, default=0, help="0 means infinite loop")
    parser.add_argument("--seed", type=int, default=None)

    parser.add_argument("--normal-min-delay", type=float, default=1.0)
    parser.add_argument("--normal-max-delay", type=float, default=2.0)

    parser.add_argument("--enable-attacks", action=argparse.BooleanOptionalAction, default=True)
    parser.add_argument("--attack-min-interval", type=float, default=30.0)
    parser.add_argument("--attack-max-interval", type=float, default=40.0)
    parser.add_argument("--attack-min-requests", type=int, default=50)
    parser.add_argument("--attack-max-requests", type=int, default=100)

    return parser.parse_args()


if __name__ == "__main__":
    run(parse_args())
