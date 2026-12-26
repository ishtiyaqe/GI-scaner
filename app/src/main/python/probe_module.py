"""Web/API probe module for Vgod Security.

Rate-limited, non-destructive probes: XSS reflection, SQLi error-based,
IDOR, SSRF. Requires explicit authorization confirmation before execution.

No external binaries. Uses urllib (stdlib) and optionally requests.
"""

import json
import urllib.request
import urllib.error
import urllib.parse
import re
import time
from collections import defaultdict

# Rate limiting: max 5 requests per second per target
_RATE_LIMIT = 5.0
_MIN_INTERVAL = 1.0 / _RATE_LIMIT
_last_request_time = defaultdict(float)


def _rate_limited(target):
    """Enforce max 5 requests/second per target. Returns wait time or 0."""
    now = time.time()
    last = _last_request_time.get(target, 0.0)
    elapsed = now - last
    if elapsed < _MIN_INTERVAL:
        return _MIN_INTERVAL - elapsed
    _last_request_time[target] = now
    return 0.0


def _fetch(url, headers=None, timeout=10):
    """Perform an HTTP GET request. Returns (status, body_text, headers_dict)."""
    req_headers = {"User-Agent": "Vgod-Security/1.0"}
    if headers:
        req_headers.update(headers)

    req = urllib.request.Request(url, headers=req_headers, method="GET")
    try:
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            body = resp.read().decode("utf-8", errors="replace")
            return resp.status, body, dict(resp.headers)
    except urllib.error.HTTPError as exc:
        try:
            body = exc.read().decode("utf-8", errors="replace")
        except Exception:
            body = ""
        return exc.code, body, dict(exc.headers)
    except urllib.error.URLError as exc:
        return 0, str(exc), {}
    except Exception as exc:
        return 0, f"Unexpected: {str(exc)}", {}


SQL_ERROR_SIGNATURES = [
    r"SQL\s*syntax",
    r"MySQL\s*server",
    r"ORA-\d{5}",
    r"Microsoft\s*ODBC",
    r"PostgreSQL",
    r"syntax\s*error",
    r"unclosed\s*quotation",
    r"javax\.sql",
    r"org\.hibernate",
    r"sqlite3",
]


def _check_sqli_errors(body):
    """Check response body for SQL error signatures."""
    hits = []
    for sig in SQL_ERROR_SIGNATURES:
        if re.search(sig, body, re.IGNORECASE):
            hits.append(sig)
    return hits


def xss_probe(url, param, headers):
    """Inject <script>alert(1)</script> into a query param and check reflection."""
    parsed = urllib.parse.urlparse(url)
    qs = urllib.parse.parse_qs(parsed.query)
    qs[param] = "<script>alert(1)</script>"
    new_query = urllib.parse.urlencode(qs, doseq=True)
    probe_url = urllib.parse.urlunparse(
        (parsed.scheme, parsed.netloc, parsed.path, parsed.params, new_query, parsed.fragment)
    )

    status, body, resp_headers = _fetch(probe_url, headers)
    reflected = "<script>alert(1)</script>" in body

    return {
        "probe": "xss",
        "parameter": param,
        "url": probe_url,
        "status": status,
        "reflected": reflected,
        "vulnerable": reflected,
    }


def sqli_probe(url, param, headers):
    """Append ' and \" to a param and check for SQL error signatures."""
    parsed = urllib.parse.urlparse(url)
    qs = urllib.parse.parse_qs(parsed.query)

    results = []
    for quote in ["'", '"']:
        test_qs = dict(qs)
        test_qs[param] = (qs.get(param, [""])[0] if qs.get(param) else "") + quote
        new_query = urllib.parse.urlencode(test_qs, doseq=True)
        probe_url = urllib.parse.urlunparse(
            (parsed.scheme, parsed.netloc, parsed.path, parsed.params, new_query, parsed.fragment)
        )
        status, body, _ = _fetch(probe_url, headers)
        hits = _check_sqli_errors(body)
        results.append({
            "quote": quote,
            "url": probe_url,
            "status": status,
            "error_signatures": hits,
            "vulnerable": len(hits) > 0,
        })

    return {
        "probe": "sqli",
        "parameter": param,
        "tests": results,
        "vulnerable": any(t["vulnerable"] for t in results),
    }


def idor_probe(url, param, headers):
    """Increment/decrement a numeric ID in query param or path."""
    parsed = urllib.parse.urlparse(url)
    qs = urllib.parse.parse_qs(parsed.query)

    results = []
    current_val = qs.get(param, [""])[0]

    # Try numeric increment/decrement on query param
    try:
        num = int(current_val)
        for delta in (1, -1, 10, -10):
            test_qs = dict(qs)
            test_qs[param] = str(num + delta)
            new_query = urllib.parse.urlencode(test_qs, doseq=True)
            probe_url = urllib.parse.urlunparse(
                (parsed.scheme, parsed.netloc, parsed.path, parsed.params, new_query, parsed.fragment)
            )
            status, body, _ = _fetch(probe_url, headers)
            results.append({
                "location": "query",
                "original": current_val,
                "modified": num + delta,
                "url": probe_url,
                "status": status,
                "body_length": len(body),
            })
    except ValueError:
        pass

    return {
        "probe": "idor",
        "parameter": param,
        "tests": results,
    }


def ssrf_probe(url, param, headers):
    """Inject http://127.0.0.1 and http://169.254.169.254 into a URL param."""
    payloads = ["http://127.0.0.1", "http://169.254.169.254"]
    parsed = urllib.parse.urlparse(url)
    qs = urllib.parse.parse_qs(parsed.query)

    results = []
    for payload in payloads:
        test_qs = dict(qs)
        test_qs[param] = payload
        new_query = urllib.parse.urlencode(test_qs, doseq=True)
        probe_url = urllib.parse.urlunparse(
            (parsed.scheme, parsed.netloc, parsed.path, parsed.params, new_query, parsed.fragment)
        )
        status, body, _ = _fetch(probe_url, headers)
        results.append({
            "payload": payload,
            "url": probe_url,
            "status": status,
            "body_length": len(body),
            "body_preview": body[:200],
        })

    return {
        "probe": "ssrf",
        "parameter": param,
        "tests": results,
    }


def run_probe(input_json):
    """Entry point called from Kotlin via Chaquopy.

    input_json: JSON string with keys:
        - target: str (URL)
        - headers: dict (optional)
        - authorization_confirmed: bool (required true)
        - xss: bool, sqli: bool, idor: bool, ssrf: bool
        - xss_param, sqli_param, idor_param, ssrf_param: str
    Returns: JSON string.
    """
    try:
        data = json.loads(input_json)
    except json.JSONDecodeError:
        return json.dumps({"error": "Invalid JSON input"})

    if not data.get("authorization_confirmed", False):
        return json.dumps({"error": "Authorization not confirmed"})

    target = data.get("target", "").strip()
    if not target:
        return json.dumps({"error": "No target specified"})

    if not target.startswith(("http://", "https://")):
        target = "http://" + target

    headers = data.get("headers", {}) or {}

    # Enforce rate limit on the target host
    wait = _rate_limited(target)
    if wait > 0:
        time.sleep(wait)

    results = {"target": target, "probes": []}

    if data.get("xss", False):
        param = data.get("xss_param", "q")
        results["probes"].append(xss_probe(target, param, headers))
        wait = _rate_limited(target)
        if wait > 0:
            time.sleep(wait)

    if data.get("sqli", False):
        param = data.get("sqli_param", "q")
        results["probes"].append(sqli_probe(target, param, headers))
        wait = _rate_limited(target)
        if wait > 0:
            time.sleep(wait)

    if data.get("idor", False):
        param = data.get("idor_param", "id")
        results["probes"].append(idor_probe(target, param, headers))
        wait = _rate_limited(target)
        if wait > 0:
            time.sleep(wait)

    if data.get("ssrf", False):
        param = data.get("ssrf_param", "url")
        results["probes"].append(ssrf_probe(target, param, headers))

    return json.dumps(results, indent=2)
