"""Serve the frontend locally when Java services run on ports 8080–8082."""

from http.client import HTTPConnection
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import mimetypes
from pathlib import Path
import re
from urllib.parse import unquote, urlsplit

FRONTEND = Path(__file__).with_name("frontend")
ASSETS = {"app.js", "shared.js", "staff.js", "student.js", "styles.css"}
SERVICE_PORTS = {"auth": 8080, "courses": 8081, "payments": 8082}
INTERNAL = {"/courses/enrollment/confirm-payment", "/payments/create"}


def route(path):
    if match := re.fullmatch(r"/(auth|courses|payments)/(health|admin/audit)", path):
        endpoint = "/actuator/health" if match[2] == "health" else "/admin/audit"
        return SERVICE_PORTS[match[1]], endpoint
    if path == "/me" or re.match(r"^/(auth|teacher|admin/(users|teacher|reports/teacher-applications))(/|$)", path):
        return 8080, None
    if re.match(r"^/(payments|admin/payments|admin/reports/payments)(/|$)", path):
        return 8082, None
    return 8081, None


class Gateway(BaseHTTPRequestHandler):
    def do_GET(self):
        target = urlsplit(self.path)
        if target.path == "/":
            self.send_asset("index.html")
        elif target.path.startswith("/assets/"):
            name = target.path.removeprefix("/assets/")
            if name in ASSETS:
                self.send_asset(name)
            else:
                self.send_error(404)
        else:
            self.proxy()

    def do_POST(self):
        self.proxy()

    def do_PUT(self):
        self.proxy()

    def do_DELETE(self):
        self.proxy()

    def send_asset(self, name):
        content = (FRONTEND / name).read_bytes()
        content_type = mimetypes.guess_type(name)[0] or "application/octet-stream"
        self.send_response(200)
        self.send_header("Content-Type", content_type + "; charset=utf-8")
        self.send_header("Content-Length", str(len(content)))
        self.send_header("Cache-Control", "no-cache")
        self.end_headers()
        self.wfile.write(content)

    def proxy(self):
        target = urlsplit(self.path)
        normalized = re.sub(r"/+", "/", unquote(target.path)).rstrip("/")
        if target.netloc or normalized in INTERNAL or any(part in {".", ".."} for part in normalized.split("/")):
            self.send_error(404)
            return
        try:
            length = int(self.headers.get("Content-Length", "0"))
        except ValueError:
            self.send_error(400)
            return
        if not 0 <= length <= 2_000_000:
            self.send_error(413)
            return
        port, endpoint = route(normalized)
        forward = target.path if endpoint is None else endpoint
        if target.query:
            forward += "?" + target.query
        headers = {key: self.headers[key] for key in ("Authorization", "Content-Type", "X-Provider-Signature")
                   if key in self.headers}
        client = HTTPConnection("127.0.0.1", port, timeout=15)
        try:
            client.request(self.command, forward, body=self.rfile.read(length) if length else None, headers=headers)
            response = client.getresponse()
            content = response.read()
        except OSError:
            self.send_error(502, "Java service unavailable")
            return
        finally:
            client.close()
        self.send_response(response.status)
        for key in ("Content-Type", "Content-Disposition"):
            if value := response.getheader(key):
                self.send_header(key, value)
        self.send_header("Content-Length", str(len(content)))
        self.end_headers()
        self.wfile.write(content)


if __name__ == "__main__":
    address = ("127.0.0.1", 8000)
    print(f"Учебный центр: http://{address[0]}:{address[1]}", flush=True)
    ThreadingHTTPServer(address, Gateway).serve_forever()
