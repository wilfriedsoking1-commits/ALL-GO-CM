#!/usr/bin/env python3
"""Deterministic UDP fault-injection proxy for loss, duplicate and replay drills.

S02/I03 require the loss and duplicate scenarios of docs/04 and docs/integration/plan-tests.md
to be reproducible instead of waiting for random Wi-Fi loss. This proxy sits between one
client and the business UDP server:

    client  ->  client_port (this proxy)  ->  upstream_port (this proxy)  ->  server
    client  <-  client_port               <-  upstream_port               <-  server

The proxy never parses, rewrites or reorders payload bytes: it forwards, drops, delays or
duplicates whole datagrams, so the application and the codec see exactly what was sent.
It is a test harness, not a production component and not a security control.
"""
from __future__ import annotations

import argparse
import socket
import sys
import threading
import time

# Bounded read size: a UDP datagram cannot exceed 65535 bytes.
MAX_DATAGRAM = 65535
POLL_SECONDS = 0.05


class FaultProxy:
    """Single-client fault-injection proxy with explicit, countable fault modes."""

    def __init__(self, server, host='127.0.0.1', port=0, drop_first_response=False,
                 duplicate_request=0, duplicate_response=False, delay_response_ms=0):
        if duplicate_request < 0 or duplicate_request > 8:
            raise ValueError('duplicate_request must be 0..8')
        if delay_response_ms < 0 or delay_response_ms > 10000:
            raise ValueError('delay_response_ms must be 0..10000')
        self.server = (str(server[0]), int(server[1]))
        self.drop_first_response = drop_first_response
        self.duplicate_request = duplicate_request
        self.duplicate_response = duplicate_response
        self.delay_response_ms = delay_response_ms
        self.stats = {'requests': 0, 'responses': 0, 'responses_dropped': 0,
                      'requests_duplicated': 0, 'responses_duplicated': 0}
        self._client_address = None
        self._stopped = False
        self._client = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self._client.bind((host, port))
        self._client.settimeout(POLL_SECONDS)
        self._upstream = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self._upstream.bind((host, 0))
        self._upstream.settimeout(POLL_SECONDS)
        self._upstream.connect(self.server)
        self._threads = []

    def start(self):
        self._threads = [
            threading.Thread(target=self._forward_requests, name='udp-proxy-up', daemon=True),
            threading.Thread(target=self._forward_responses, name='udp-proxy-down', daemon=True),
        ]
        for thread in self._threads:
            thread.start()
        return self

    def address(self):
        """Client-facing address to hand to the client under test."""
        return self._client.getsockname()

    def client_port(self):
        return self._client.getsockname()[1]

    def _forward_requests(self):
        while not self._stopped:
            try:
                data, client = self._client.recvfrom(MAX_DATAGRAM)
            except socket.timeout:
                continue
            except OSError:
                return
            self._client_address = client
            self.stats['requests'] += 1
            copies = 1 + self.duplicate_request
            for index in range(copies):
                try:
                    self._upstream.send(data)
                except OSError:
                    return
                if index:
                    self.stats['requests_duplicated'] += 1

    def _forward_responses(self):
        while not self._stopped:
            try:
                data, _ = self._upstream.recvfrom(MAX_DATAGRAM)
            except socket.timeout:
                continue
            except OSError:
                return
            self.stats['responses'] += 1
            if self.drop_first_response and self.stats['responses_dropped'] == 0:
                self.stats['responses_dropped'] = 1
                continue
            if self.delay_response_ms:
                time.sleep(self.delay_response_ms / 1000)
            if self._client_address is None:
                continue
            try:
                self._client.sendto(data, self._client_address)
                if self.duplicate_response:
                    self._client.sendto(data, self._client_address)
                    self.stats['responses_duplicated'] += 1
            except OSError:
                return

    def stop(self):
        self._stopped = True
        for sock in (self._client, self._upstream):
            try:
                sock.close()
            except OSError:
                pass
        for thread in self._threads:
            thread.join(1)
        return self.stats

    def __enter__(self):
        return self.start()

    def __exit__(self, *_):
        self.stop()


def main():
    parser = argparse.ArgumentParser(description='UDP fault-injection proxy for loss/replay drills')
    parser.add_argument('--server', required=True, help='business server as HOST:PORT (UDP)')
    parser.add_argument('--host', default='127.0.0.1', help='loopback address to bind (default 127.0.0.1)')
    parser.add_argument('--port', type=int, default=0, help='client-facing port, 0 = ephemeral')
    parser.add_argument('--drop-first-response', action='store_true',
                        help='drop exactly one server response to force a client retry')
    parser.add_argument('--duplicate-request', type=int, default=0, metavar='N',
                        help='send each client datagram N extra times to the server')
    parser.add_argument('--duplicate-response', action='store_true', help='send each response twice')
    parser.add_argument('--delay-ms', type=int, default=0, help='delay each response by N milliseconds')
    parser.add_argument('--duration', type=float, default=0, help='stop after N seconds (0 = until Ctrl+C)')
    args = parser.parse_args()
    host, _, port = args.server.rpartition(':')
    if not host or not port.isdigit():
        parser.error('--server must be HOST:PORT')
    try:
        proxy = FaultProxy((host, int(port)), host=args.host, port=args.port,
                           drop_first_response=args.drop_first_response,
                           duplicate_request=args.duplicate_request,
                           duplicate_response=args.duplicate_response,
                           delay_response_ms=args.delay_ms)
    except (OSError, ValueError) as failure:
        print(f'proxy cannot start: {failure}', file=sys.stderr)
        return 2
    proxy.start()
    print(f'fault proxy listening on {proxy.address()[0]}:{proxy.address()[1]} -> {host}:{port}')
    if args.drop_first_response:
        print('mode: drop the first response once')
    if args.duplicate_request:
        print(f'mode: duplicate each request {args.duplicate_request} extra time(s)')
    if args.duplicate_response:
        print('mode: duplicate each response')
    if args.delay_ms:
        print(f'mode: delay each response by {args.delay_ms} ms')
    try:
        deadline = time.monotonic() + args.duration if args.duration else None
        while deadline is None or time.monotonic() < deadline:
            time.sleep(0.2)
    except KeyboardInterrupt:
        pass
    finally:
        stats = proxy.stop()
    print('fault proxy summary: '
          + ', '.join(f'{key}={value}' for key, value in stats.items()))
    return 0


if __name__ == '__main__':
    sys.exit(main())
