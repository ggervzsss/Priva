"""Independent v1 implementation for the public synthetic test vector only.
Run with uv run --with 'cryptography>=44' verification/interop.py
"""
from base64 import b64decode, b64encode
import json
from pathlib import Path
import sys
from cryptography.exceptions import InvalidTag
from cryptography.hazmat.primitives.ciphers.aead import AESGCM
from cryptography.hazmat.primitives.kdf.argon2 import Argon2id

fixture = Path(__file__).resolve().parents[1]/"app/src/test/resources/v1.priva.json"
at = "2026-12-15T08:05:00Z"
common = dict(favorite=True, createdAt=at, updatedAt=at)
payload = dict(schemaVersion=1, exportedAt=at, records=[
    dict(common, id="10000000-0000-4000-8000-000000000001", type="account", serviceId="custom",
         serviceName="Library", title="借書", label="Home", identifier="a@example.test", password="  demo=🌧\n "),
    dict(common, id="10000000-0000-4000-8000-000000000002", type="developer", serviceId="brevo",
         serviceName="Brevo", title="Checkout", environment="Production",
         variables=[dict(name="TEST_B", value='  你好="demo"\n '), dict(name="_A", value="e\u0301")])
])

def encode(value):
    return json.dumps(value, ensure_ascii=False, sort_keys=True, separators=(",",":")).encode()

def b64(data):
    return b64encode(data).decode()

def cipher(doc, phrase="synthetic passphrase 🗝"):
    return AESGCM(Argon2id(salt=b64decode(doc["kdf"]["salt"]),length=32,iterations=3,
                          lanes=4,memory_cost=65536).derive(phrase.encode()))

if "--generate" in sys.argv:
    header = dict(format="priva-backup",version=1,
        kdf=dict(name="argon2id",version=19,iterations=3,parallelism=4,memoryKiB=65536,salt=b64(bytes(range(16)))),
        cipher=dict(name="AES-256-GCM",nonce=b64(bytes(range(16,28)))))
    sealed = cipher(header).encrypt(bytes(range(16,28)),encode(payload),encode(header))
    fixture.write_bytes(encode(dict(header,ciphertext=b64(sealed))))

def authenticate(path, phrase="synthetic passphrase 🗝"):
    doc = json.loads(path.read_bytes())
    encrypted = b64decode(doc.pop("ciphertext"))
    nonce = b64decode(doc["cipher"]["nonce"])
    aes = cipher(doc, phrase)
    decoded = json.loads(aes.decrypt(nonce, encrypted, encode(doc)))
    try:
        aes.decrypt(nonce, encrypted[:-1] + bytes([encrypted[-1]^1]), encode(doc))
    except InvalidTag:
        return decoded
    else:
        raise AssertionError("modified tag accepted")

for path in [fixture] + [Path(a) for a in sys.argv[1:] if a != "--generate"]:
    assert authenticate(path) == payload
    print(path.name, "decoded exactly and rejected altered tag")

def check_transfer(transfer, destination='api36.priva.json'):
    first, second = [authenticate(transfer / name, "separate synthetic backup")
                     for name in ("api33.priva.json", destination)]
    assert first["records"] == second["records"]
    assert first["exportedAt"] != second["exportedAt"]
    assert len(first["records"]) == 6
    for item, env in zip(first["records"][-2:], ["Production", "Test"]):
        assert item["environment"] == env
        assert item["variables"] == [
            dict(name="BREVO_API_KEY", value=f'  {env}=你好"=\n '),
            dict(name="_SECOND", value="Δ🦉")]
    print(transfer.parent.name, destination, "API 33 and 36 transfer matched all six records and rejected altered tags")


root = Path(__file__).resolve().parent
check_transfer(root / "transfer")
check_transfer(root / "beta" / "transfer")
check_transfer(root / "beta" / "transfer", "api36-final.priva.json")
check_transfer(root / "beta" / "transfer", "api36-x6895.priva.json")
check_transfer(root / "rc1" / "transfer")
