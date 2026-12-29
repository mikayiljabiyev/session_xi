"""Exercise the production proxy and restore path on loopback, without installing a CA."""
from contextlib import contextmanager
from http.client import HTTPSConnection
import json
import os
from pathlib import Path
import secrets
import ssl
import subprocess
import sys
from tempfile import TemporaryDirectory
from time import sleep

ROOT = Path(__file__).resolve().parents[1]
ORIGIN = "https://localhost:8443"


@contextmanager
def service(command, env):
    process = subprocess.Popen(command, cwd=ROOT, env=env)
    try:
        yield process
    finally:
        if process.poll() is None:
            process.terminate()
            process.wait(timeout=10)


def ready(process, check):
    for _ in range(100):
        if process.poll() is not None:
            raise RuntimeError("Service exited during startup")
        try:
            if check():
                return
        except OSError:
            pass
        sleep(.1)
    raise RuntimeError("Service failed readiness check")


def run(temp):
    env = dict(os.environ, XI_ORIGIN=ORIGIN, PORT="7099", XI_PORT="7099",
               XI_HOST="127.0.0.1", XI_DB=str(temp / "live.sqlite"),
               XI_WEB=str(ROOT / "frontend/dist"), XDG_DATA_HOME=str(temp),
               XDG_CONFIG_HOME=str(temp), HOME=str(temp))
    config = temp / "Caddyfile"
    config.write_text("""{
    admin off
    auto_https disable_redirects
    default_bind 127.0.0.1
    skip_install_trust
    local_certs
}
""" + (ROOT / "deploy/Caddyfile").read_text())
    java = ["java", "-cp", "backend/target/classes:backend/target/dependency/*", "WebServer"]
    with service(["caddy", "run", "--config", str(config)], env) as proxy:
        def request(path, body=None, cookie="", status=200):
            cert = next(temp.rglob("authorities/local/root.crt"), None)
            if not cert:
                raise FileNotFoundError("Temporary CA pending")
            client = HTTPSConnection("localhost", 8443, timeout=3,
                                     context=ssl.create_default_context(cafile=str(cert)))
            try:
                client.request("GET" if body is None else "POST", path,
                               None if body is None else json.dumps(body),
                               {"Content-Type": "application/json", "X-Session-XI": "1",
                                "Origin": ORIGIN, "Cookie": cookie})
                response = client.getresponse()
                data = response.read()
                if response.status != status:
                    raise RuntimeError(f"{path} returned {response.status}")
                return response.headers, data
            finally:
                client.close()

        ready(proxy, lambda: request("/")[1])
        headers, html = request("/")
        assert b"Session XI" in html and "frame-ancestors" in headers["Content-Security-Policy"]
        assert "max-age" in headers["Strict-Transport-Security"]
        assert request("/sw.js")[0]["Cache-Control"] == "no-cache"
        credentials = {"name": "testcoach", "password": secrets.token_hex(20)}
        with service(java, env) as app:
            ready(app, lambda: request("/api/health", status=200)[1] if listening() else False)
            headers, _ = request("/api/register", credentials)
            raw = headers["Set-Cookie"]
            assert all(item in raw for item in ("Secure", "HttpOnly", "SameSite=Lax"))
            assert headers["Cache-Control"] == "no-store"
            cookie = raw.split(";")[0]
            team = {"revision": 0, "data": {"name": "Practice group", "players": [], "practices": []}}
            request("/api/teams", team, cookie)
            subprocess.run([sys.executable, "backend/backup.py", env["XI_DB"],
                            str(temp / "backups"), "--rotate", "14"], cwd=ROOT, check=True)
        backup = next((temp / "backups").glob("*.sqlite"))
        restored = temp / "restore.sqlite"
        restored.write_bytes(backup.read_bytes())
        with service(java, dict(env, XI_DB=str(restored))) as app:
            ready(app, listening)
            request("/api/teams", cookie=cookie, status=401)
            headers, _ = request("/api/login", credentials)
            fresh = headers["Set-Cookie"].split(";")[0]
            assert json.loads(request("/api/teams", cookie=fresh)[1])[0]["data"] == team["data"]
        print("HTTPS, headers, snapshot, session expiry and restored sign-in passed")


def listening():
    from socket import create_connection
    with create_connection(("127.0.0.1", 7099), timeout=.2):
        return True


if __name__ == "__main__":
    with TemporaryDirectory() as directory:
        run(Path(directory))
