"""Initialize a new checkout once. Run with --help for CI options."""
import argparse
import os
from pathlib import Path
import re
import secrets
import subprocess
import tempfile

os.chdir(Path(__file__).resolve().parents[1])
os.umask(0o077)
args = argparse.ArgumentParser()
args.add_argument("--keys-only", action="store_true")
args.add_argument("--non-interactive", action="store_true")
for key in ["name", "group", "artifact", "package", "integrations"]:
    args.add_argument("--" + key)
options = args.parse_args()


def choose(key, default):
    value = getattr(options, key)
    if value is None and not options.non_interactive:
        value = input(f"{key} [{default}]: ").strip()
    return value or default


def check(path):
    if path.exists() or path.is_symlink():
        raise SystemExit(f"Refusing to overwrite {path}")


def keys():
    folder = Path(".keys")
    check(folder)
    with tempfile.TemporaryDirectory() as tmp:
        private = Path(tmp) / "private.pem"
        public = Path(tmp) / "public.pem"
        subprocess.run(["openssl", "genpkey", "-algorithm", "RSA", "-pkeyopt",
                        "rsa_keygen_bits:3072", "-out", private], check=True, stderr=subprocess.PIPE)
        subprocess.run(["openssl", "pkey", "-in", private, "-pubout", "-out", public], check=True)
        folder.mkdir(mode=0o700)
        for file in [private, public]:
            with (folder / file.name).open("xb") as output:
                output.write(file.read_bytes())


if options.keys_only:
    keys()
    raise SystemExit()

check(Path(".env"))
old = "com.mayeconcept.skeleton"
name = choose("name", "Spring Boot Skeleton")
group = choose("group", "com.mayeconcept")
artifact = choose("artifact", "spring-boot-skeleton")
package = choose("package", old if group == "com.mayeconcept" else group + ".skeleton")
features = choose("integrations", "none").split(",")
if not re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9 ._-]{0,79}", name):
    raise SystemExit("Invalid project name")
if not re.fullmatch(r"[a-z][a-z0-9_-]*", artifact):
    raise SystemExit("Invalid artifact ID")
reserved = set("abstract assert boolean break byte case catch char class const continue default do double else enum extends final finally float for goto if implements import instanceof int interface long native new package private protected public return short static strictfp super switch synchronized this throw throws transient try void volatile while true false null".split())
for value in [group, package]:
    if not re.fullmatch(r"[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+", value) or reserved.intersection(value.split(".")):
        raise SystemExit("Invalid Java namespace")
if features != ["none"] and not set(features) <= {"redis", "s3", "jobs"}:
    raise SystemExit("Choose none or a comma-separated subset of redis,s3,jobs")
moves = []
for root in Path("src").glob("*/java"):
    source = root / old.replace(".", "/")
    dest = root / package.replace(".", "/")
    if not source.is_dir() or source.is_symlink():
        raise SystemExit(f"Expected an unmodified project at {source}")
    if dest != source:
        check(dest)
        if source in dest.parents:
            raise SystemExit("Nested destination would move the source into itself")
    moves.append((source, dest))
pom = Path("pom.xml")
xml = pom.read_text()
if "<artifactId>spring-boot-skeleton</artifactId>" not in xml:
    raise SystemExit("Expected the original Maven coordinates")
keys()
for source, dest in moves:
    if source != dest:
        for java in source.rglob("*.java"):
            java.write_text(java.read_text().replace(old, package))
        dest.parent.mkdir(parents=True, exist_ok=True)
        source.rename(dest)
pom.write_text(xml.replace("com.mayeconcept", group).replace("spring-boot-skeleton", artifact))
factories = Path("src/main/resources/META-INF/spring.factories")
factories.write_text(factories.read_text().replace(old, package))
properties = Path("src/main/resources/application.properties")
properties.write_text(properties.read_text().replace("Spring Boot Skeleton", name).replace("springboot-skeleton", artifact))
env = Path(".env.example").read_text().replace("DB_PASSWORD=\n", "DB_PASSWORD=" + secrets.token_hex(24) + "\n")
if "redis" in features:
    env = env.replace("CACHE_TYPE=caffeine", "CACHE_TYPE=redis").replace("RATE_LIMIT_BACKEND=local", "RATE_LIMIT_BACKEND=redis")
if "s3" in features:
    env = env.replace("STORAGE_DRIVER=local", "STORAGE_DRIVER=s3")
if "jobs" in features:
    env = env.replace("JOBS_ENABLED=false", "JOBS_ENABLED=true").replace("JOB_WORKER_ENABLED=false", "JOB_WORKER_ENABLED=true")
with Path(".env").open("x") as f:
    f.write(env.replace("Spring Boot Skeleton", name).replace("springboot-skeleton", artifact))
if package != old:
    subprocess.run(["mvnw.cmd" if os.name == "nt" else "./mvnw", "-q", "spotless:apply"], check=True)
if "redis" in features:
    print("Start Redis with docker compose --profile redis up -d redis")
if "s3" in features:
    print("Before starting, set S3_BUCKET and S3_REGION in .env and configure AWS credentials.")
print("Initialized. Run make infra-up, make seed and make dev.")
