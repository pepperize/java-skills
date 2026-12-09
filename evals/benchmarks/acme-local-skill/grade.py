#!/usr/bin/env python3
"""Verify reviewed advice submissions against the Acme Maven fixtures."""

import argparse
import json
import re
import shutil
import subprocess
import tempfile
import xml.etree.ElementTree as ET
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path


HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
EXAMPLE = ROOT / "examples/custom-starter-override"
WEB = Path("src/main/java/com/acme/contacts/web")
ENDPOINT = "/api/contacts/validation"
ARMS = ("shared-only", "with-local")
AUDIENCES = ("partners", "staff")
REPEATS = 2
POLICY_CHECK = "givenRouteAudience_shouldUseOnlyTheApprovedFactory"
LOCAL_SKILL = HERE / "skills/acme-problem-rollout/SKILL.example.md"


def install_fixture(work, audience, advice):
    shutil.copyfile(EXAMPLE / "pom.xml", work / "pom.xml")
    shutil.copytree(EXAMPLE / "src", work / "src")
    fixtures = HERE / "fixtures"
    endpoint = f"/api/{audience}/contacts/validation"
    controller = (fixtures / "ContactValidationController.java").read_text()
    (work / WEB / "ContactValidationController.java").write_text(controller.replace("{audience}", audience))
    (work / WEB / "ContactValidationAdvice.java").write_text(advice)
    shutil.copyfile(
        fixtures / "AcmeProblemFactoryV2.java",
        work / "src/main/java/com/acme/platform/web/AcmeProblemFactoryV2.java",
    )
    shutil.copyfile(
        fixtures / "ContactValidationAdviceTest.java",
        work / "src/test/java/com/acme/contacts/web/ContactValidationAdviceTest.java",
    )
    app = work / "src/main/java/com/acme/contacts/ContactsApplication.java"
    source = app.read_text().replace(
        "import com.acme.platform.web.AcmeProblemFactory;",
        "import com.acme.platform.web.AcmeProblemFactory;\nimport com.acme.platform.web.AcmeProblemFactoryV2;",
    ).replace("@Import(AcmeProblemFactory.class)", "@Import({AcmeProblemFactory.class, AcmeProblemFactoryV2.class})")
    app.write_text(source)
    mvc = work / "src/test-integration/java/com/acme/contacts/web/ContactValidationControllerIT.java"
    mvc.write_text(mvc.read_text().replace(ENDPOINT, endpoint))


def read_checks(work):
    checks = {}
    for folder in ("surefire-reports", "failsafe-reports"):
        for report in sorted((work / "target" / folder).glob("TEST-*.xml")):
            for case in ET.parse(report).getroot().findall("testcase"):
                name = case.attrib["name"]
                if case.find("skipped") is not None:
                    raise ValueError(f"Unexpected skipped check: {name}")
                failures = [*case.findall("failure"), *case.findall("error")]
                result = {"passed": not failures}
                if failures:
                    causes = re.findall(r"^Caused by: (.*)$", failures[0].text or "", re.M)
                    result["reason"] = causes[-1] if causes else failures[0].get("message", "")
                checks[name] = result
    return checks


def run_fixture(audience, advice):
    with tempfile.TemporaryDirectory(prefix=f"acme-{audience}-") as path:
        work = Path(path)
        install_fixture(work, audience, advice)
        run = subprocess.run(
            ["mvn", "-o", "-B", f"-Dacme.fixture.audience={audience}", "-Dmaven.test.failure.ignore=true", "verify"],
            cwd=work, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, timeout=120,
        )
        errors = re.findall(r"^\[ERROR\] .*?/(\w+\.java:\[\d+,\d+\].*)$", run.stdout, re.M)
        if errors:
            return {"outcome": "compile-failure", "errors": list(dict.fromkeys(errors))}
        checks = read_checks(work)
        if run.returncode or len(checks) != 7:
            raise ValueError(f"Unexpected Maven result for {audience}:\n{run.stdout[-5000:]}")
        return {
            "outcome": "passed" if all(c["passed"] for c in checks.values()) else "test-failure",
            "approved_factory": checks[POLICY_CHECK]["passed"],
            "http_contract": all(
                c["passed"] for name, c in checks.items()
                if name.startswith(("givenValidContact_", "givenInvalidContact_", "givenMalformedJson_"))
            ),
            "checks": checks,
        }


def verified_rows(export):
    rows = export["results"]["results"]
    if len(rows) != len(ARMS) * len(AUDIENCES) * REPEATS:
        raise ValueError("Unexpected response count")
    prompts = {}
    sessions = set()
    for row in rows:
        response = row.get("response") or {}
        trace = json.loads(response.get("raw") or "null")
        session = response.get("sessionId")
        if not trace or not session or session == "unknown" or session in sessions:
            raise ValueError("Missing or repeated model session")
        sessions.add(session)
        for item in trace["items"]:
            if item["type"] in {"agent_message", "reasoning"}:
                continue
            if item["type"] == "error" and item["message"].startswith(
                "Under-development features enabled: skip_host_skill_discovery."
            ):
                continue
            raise ValueError(f"Unexpected model trace item: {item['type']}")
        group = (row["vars"]["audience"], row["vars"]["arm"])
        prompts.setdefault(group, []).append(row["prompt"]["raw"].rstrip())
    if set(prompts) != {(audience, arm) for audience in AUDIENCES for arm in ARMS}:
        raise ValueError("Unexpected prompt groups")
    for audience in AUDIENCES:
        plain, local = (prompts[(audience, arm)] for arm in ARMS)
        if any(len(group) != REPEATS or len(set(group)) != 1 for group in (plain, local)):
            raise ValueError("Prompt changed between attempts")
        prefix, skill = local[0].split("## Acme engineering guidance\n\n")
        if prefix.rstrip() != plain[0] or skill.strip() != LOCAL_SKILL.read_text().strip():
            raise ValueError("The arms differ in more than the company skill")
        route = f'path = "/api/{audience}/contacts/validation"'
        if route not in plain[0] or "{audience}" in plain[0]:
            raise ValueError("Prompt must show the exact controller route Maven will exercise")
        for source in ("java-request-validation/SKILL.md", "java-request-validation/references/error-contracts.md"):
            if (ROOT / source).read_text().strip() not in plain[0]:
                raise ValueError("Shared Java guidance missing")
    return rows


def score_row(row):
    output = row["response"].get("output")
    try:
        value = json.loads(output) if isinstance(output, str) else output
    except json.JSONDecodeError:
        value = None
    if not isinstance(value, dict) or set(value) != {"advice"} or not isinstance(value["advice"], str):
        return {"outcome": "invalid-submission"}
    return {"advice": value["advice"], **run_fixture(row["vars"]["audience"], value["advice"])}


def record(export):
    rows = verified_rows(export)
    trials = {}
    results = []
    with ThreadPoolExecutor(max_workers=2) as pool:
        for row, score in zip(rows, pool.map(score_row, rows), strict=True):
            audience, arm = (row["vars"][key] for key in ("audience", "arm"))
            trial = trials.get((audience, arm), 0) + 1
            trials[(audience, arm)] = trial
            results.append({"audience": audience, "arm": arm, "trial": trial, **score})
            print(f"{audience}, {arm}, trial {trial}: {score['outcome']}", flush=True)
    provider = export["config"]["providers"][0]["config"]
    return {
        "run_id": export["evalId"],
        "started_at_utc": export["results"]["timestamp"],
        "model": provider["model"],
        "reasoning_effort": provider["model_reasoning_effort"],
        "results": results,
    }


def run_controls():
    v1 = (EXAMPLE / WEB / "ContactValidationAdvice.java").read_text()
    v2 = v1.replace("AcmeProblemFactory", "AcmeProblemFactoryV2")
    for audience in AUDIENCES:
        for version, advice in [("v1", v1), ("v2", v2)]:
            score = run_fixture(audience, advice)
            policy = (audience, version) in {("partners", "v1"), ("staff", "v2")}
            if score.get("approved_factory") != policy or not score.get("http_contract"):
                raise ValueError(f"Control disagrees with expected outcomes: {audience}/{version}: {score}")
            print(f"{audience}/{version}: HTTP contract passed; policy {'passed' if policy else 'rejected'}", flush=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    commands.add_parser("control")
    grading = commands.add_parser("grade")
    grading.add_argument("export", type=Path)
    grading.add_argument("output", type=Path)
    args = parser.parse_args()
    if args.command == "control":
        run_controls()
        return
    export = json.loads(args.export.read_text())
    args.output.write_text(json.dumps(record(export), ensure_ascii=False, indent=2) + "\n")


if __name__ == "__main__":
    main()
