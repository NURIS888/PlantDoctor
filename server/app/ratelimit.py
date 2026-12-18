"""Simple in-memory rate limit per client IP (sliding window).

The IP is only kept in memory for the length of the window and is never written to the database.
For several server processes, replace this with a shared store such as Redis.
"""
import time
from collections import defaultdict, deque
from threading import Lock


class RateLimiter:
    def __init__(self, max_requests: int, window_seconds: float):
        self.max_requests = max_requests
        self.window = window_seconds
        self._hits: dict[str, deque] = defaultdict(deque)
        self._lock = Lock()

    def allow(self, key: str) -> bool:
        now = time.monotonic()
        with self._lock:
            q = self._hits[key]
            while q and now - q[0] > self.window:
                q.popleft()
            if len(q) >= self.max_requests:
                return False
            q.append(now)
            if len(self._hits) > 10_000:  # forget idle clients so memory stays small
                for k in [k for k, v in self._hits.items() if not v]:
                    del self._hits[k]
            return True
