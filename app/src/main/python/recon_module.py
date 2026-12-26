"""Recon module for Vgod Security.

Pure Python socket-based port scanning, DNS enumeration, and HTTP header grabbing.
No nmap, no external binaries. All packages installed at build time via Chaquopy pip.
"""

import socket
import json
import urllib.request
import urllib.error
from concurrent.futures import ThreadPoolExecutor, as_completed


def port_scan(target, start_port, end_port, workers=50):
    """Scan TCP ports using socket.connect_ex(). Returns list of open ports."""
    open_ports = []

    def check_port(port):
        try:
            with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as s:
                s.settimeout(2.0)
                result = s.connect_ex((target, port))
                if result == 0:
                    try:
                        service = socket.getservbyport(port)
                    except OSError:
                        service = "unknown"
                    return {"port": port, "service": service, "state": "open"}
        except Exception:
            pass
        return None

    try:
        with ThreadPoolExecutor(max_workers=workers) as executor:
            futures = {
                executor.submit(check_port, p): p
                for p in range(start_port, end_port + 1)
            }
            for future in as_completed(futures):
                result = future.result()
                if result:
                    open_ports.append(result)
    except Exception as exc:
        return {"error": f"Port scan failed: {str(exc)}"}

    open_ports.sort(key=lambda x: x["port"])
    return open_ports


def dns_enum(host):
    """DNS enumeration using socket.gethostbyname_ex() plus optional dnspython."""
    result = {"host": host, "records": {}}

    try:
        aliases, _, ip_list = socket.gethostbyname_ex(host)
        result["records"]["aliases"] = aliases
        result["records"]["ips"] = ip_list
    except socket.gaierror as exc:
        result["records"]["error"] = str(exc)

    # Optional dnspython for richer records
    try:
        import dns.resolver  # type: ignore
        for rtype in ("A", "AAAA", "MX", "NS", "TXT", "CNAME"):
            try:
                answers = dns.resolver.resolve(host, rtype)
                result["records"][rtype] = [str(r) for r in answers]
            except Exception:
                result["records"][rtype] = []
    except ImportError:
        result["records"]["dnspython"] = "not installed"

    return result


def http_headers(url):
    """Grab HTTP headers using urllib (stdlib)."""
    if not url.startswith(("http://", "https://")):
        url = "http://" + url

    headers_out = {}
    try:
        req = urllib.request.Request(
            url,
            headers={"User-Agent": "Vgod-Security/1.0"},
            method="GET",
        )
        with urllib.request.urlopen(req, timeout=10) as resp:
            headers_out = dict(resp.headers)
            headers_out["_status"] = resp.status
            headers_out["_url"] = resp.geturl()
    except urllib.error.URLError as exc:
        headers_out = {"error": str(exc)}
    except Exception as exc:
        headers_out = {"error": f"Unexpected: {str(exc)}"}

    return headers_out


def run_recon(input_json):
    """Entry point called from Kotlin via Chaquopy.

    input_json: JSON string with keys:
        - target: str
        - port_start: int (default 1)
        - port_end: int (default 1024)
        - workers: int (default 50)
        - do_dns: bool (default true)
        - do_http: bool (default true)
    Returns: JSON string.
    """
    try:
        data = json.loads(input_json)
    except json.JSONDecodeError:
        return json.dumps({"error": "Invalid JSON input"})

    target = data.get("target", "").strip()
    if not target:
        return json.dumps({"error": "No target specified"})

    port_start = int(data.get("port_start", 1))
    port_end = int(data.get("port_end", 1024))
    workers = int(data.get("workers", 50))

    result = {"target": target}

    # Resolve hostname to IP if needed
    scan_target = target
    try:
        socket.gethostbyname(target)
    except socket.gaierror:
        scan_target = target  # pass through; port_scan will report error

    result["ports"] = port_scan(scan_target, port_start, port_end, workers)

    if data.get("do_dns", True):
        result["dns"] = dns_enum(target)

    if data.get("do_http", True):
        result["http"] = http_headers(target)

    return json.dumps(result, indent=2)
