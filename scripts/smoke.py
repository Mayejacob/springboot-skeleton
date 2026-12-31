"""Smoke test a locally built image against disposable PostgreSQL and SMTP containers."""
import json
import os
from pathlib import Path
import re
import secrets
import subprocess
import tempfile
import time
from urllib.request import Request, urlopen


def docker(*args):
    return subprocess.check_output(["docker", *args], text=True).strip()


def request(url, data=None, token=None):
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = "Bearer " + token
    req = Request(url, json.dumps(data).encode() if data else None, headers)
    with urlopen(req, timeout=10) as response:
        return json.loads(response.read() or b"{}")


def wait_for(check):
    for _ in range(60):
        try:
            result = check()
            if result:
                return result
        except (OSError, IndexError, subprocess.CalledProcessError):
            pass
        time.sleep(1)
    raise RuntimeError("Timed out waiting for smoke test dependency")


def base(container, port):
    return "http://" + docker("port", container, str(port)).splitlines()[0]


image = os.environ.get("SMOKE_IMAGE", "spring-boot-skeleton:local")
network = "smoke-" + secrets.token_hex(5)
password = secrets.token_hex(20)
containers = []
docker("network", "create", network)


def start(*args):
    cid = docker("run", "-d", "--network", network, *args)
    containers.append(cid)
    return cid


try:
    with tempfile.TemporaryDirectory() as temp:
        private, public = (Path(temp) / (name + ".pem") for name in ["private", "public"])
        subprocess.run(["openssl", "genpkey", "-algorithm", "RSA", "-out", private],
                       stderr=subprocess.PIPE, check=True)
        subprocess.run(["openssl", "pkey", "-in", private, "-pubout", "-out", public], check=True)
        # Only the two disposable files are mounted. The host directory stays owner-only.
        private.chmod(0o644)
        public.chmod(0o644)
        db = start("--network-alias", "db", "-e", "POSTGRES_USER=skeleton",
                   "-e", "POSTGRES_PASSWORD="+password, "postgres:17-alpine")
        mail = start("--network-alias", "mail", "-p", "127.0.0.1::8025", "axllent/mailpit:v1.27")
        wait_for(lambda: "accepting connections" in docker("exec", db, "pg_isready", "-U", "skeleton"))
        env = dict(DB_HOST="db", DB_PASSWORD=password, MAIL_ENABLED="true", MAIL_HOST="mail",
                   MAIL_TLS="false", MAIL_FROM="test@example.org", FRONTEND_URL="https://example.org",
                   JWT_PRIVATE_KEY_PATH="/private.pem", JWT_PUBLIC_KEY_PATH="/public.pem")
        args = ["-v", f"{private}:/private.pem:ro", "-v", f"{public}:/public.pem:ro"]
        for key, value in env.items():
            args.extend(["-e", key+"="+value])
        seed = start(*args, "-e", "LOG_FILE_ENABLED=false", image, "--app.command=seed",
                     "--spring.main.web-application-type=none")
        if docker("wait", seed) != "0":
            raise RuntimeError("Seed failed")
        assert "/app/logs/" not in docker("diff", seed)
        api = start("-p", "127.0.0.1::8080", *args, image)
        url = base(api, 8080)
        wait_for(lambda: request(url+"/actuator/health/readiness")["status"] == "UP")
        assert docker("exec", api, "id", "-u") != "0"
        credentials = dict(email="alex@example.org", password=secrets.token_hex(12))
        auth = url + "/api/v1/auth/"
        request(auth+"register", dict(credentials, firstName="Alex", lastName="Test"))
        inbox = base(mail, 8025) + "/api/v1/"
        message = wait_for(lambda: request(inbox+"messages")["messages"][0])
        html = request(inbox+"message/"+message["ID"])["HTML"]
        link = re.search(r"#token=([\w-]+)", html)
        assert link and "Hello" in html and "Alex" in html
        request(auth+"verify-email", {"token": link.group(1)})
        session = request(auth+"login", credentials)["data"]
        profile = request(url+"/api/v1/users/me", token=session["accessToken"])
        assert profile["data"]["email"] == credentials["email"]
        trace = "smoke-" + secrets.token_hex(8)
        with urlopen(Request(url+"/actuator/health", headers={"X-Request-ID": trace}), timeout=10) as response:
            assert response.headers["X-Request-ID"] == trace
        logs = wait_for(lambda: trace in docker("exec", api, "cat", "/app/logs/application.log"))
        assert logs
        docker("exec", api, "test", "-w", "/app/logs/error.log")
        output = docker("exec", api, "cat", "/app/logs/application.log")
        console = docker("logs", api)
        assert any(json.loads(line).get("requestId") == trace for line in console.splitlines()
                   if line.startswith("{") and trace in line)
        for secret in (password, credentials["password"], link.group(1), session["accessToken"], session["refreshToken"]):
            assert secret not in output and secret not in console
        wait_for(lambda: docker("inspect", "--format", "{{.State.Health.Status}}", api) == "healthy")
        print("Seed, health, non-root runtime, SMTP, verification, login and profile passed")
except Exception:
    if containers:
        print(docker("logs", "--tail", "10", containers[-1])[-1800:])
    raise
finally:
    for cid in reversed(containers):
        docker("rm", "-fv", cid)
    docker("network", "rm", network)
