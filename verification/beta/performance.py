"""Report the nearest-rank 95th percentile from full QA runs. Run with python3."""
import csv
from pathlib import Path

base = Path(__file__).resolve().parent
targets = {"search_ns": 150, "save_ns": 500, "unlock_ns": 2000}


def timings(path, api):
    with path.open(encoding="utf-8") as stream:
        data = list(csv.DictReader(stream))
    if [int(row["iteration"]) for row in data] != list(range(1, 51)):
        raise ValueError(f"{path} must include trials 1 through 50")
    if any(row["api"] != str(api) for row in data):
        raise ValueError(f"Unexpected API level in {path}")
    result = {}
    for task in targets:
        samples = sorted(int(row[task]) for row in data)
        if min(samples) <= 0:
            raise ValueError(f"Invalid {task} duration")
        result[task] = samples[47] / 1_000_000
    return result


if __name__ == "__main__":
    old = timings(base.parent / "timings/infinix-api33.csv", 33)
    beta = timings(base / "infinix-api33.csv", 33)
    phone16 = timings(base / "infinix-api36.csv", 36)
    print("Task        X670 preview    X670 Beta    X6895 Beta   Target")
    for task, limit in targets.items():
        print(f"{task[:-3]:10} {old[task]:9.2f} ms {beta[task]:9.2f} ms {phone16[task]:9.2f} ms   <{limit} ms")
    if any(run[key] >= limit for run in (beta, phone16) for key, limit in targets.items()):
        raise SystemExit("One or more device timings exceeded the target")
