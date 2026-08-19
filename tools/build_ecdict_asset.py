#!/usr/bin/env python3
"""Build the bundled English dictionary from an ECDICT CSV snapshot.

The checked-in asset is intentionally a filtered, deterministic subset of the
upstream dictionary.  Existing asset entries are treated as the compatibility
baseline, then all tagged exam entries are added before high-frequency entries
fill the requested size.  The upstream 66 MB snapshot is never copied into
the APK or committed to the repository.

Example (from the repository root)::

    python tools/build_ecdict_asset.py \
      --source build/tmp/ecdict-source/ecdict.csv \
      --target-count 40000

Run with ``--check`` in CI to validate the current asset without rewriting it.
"""

from __future__ import annotations

import argparse
import csv
import html
import re
import sys
from pathlib import Path


DEFAULT_SOURCE = Path("build/tmp/ecdict-source/ecdict.csv")
DEFAULT_ASSET = Path("app/src/main/assets/ecdict_core.csv")
OUTPUT_FIELDS = ("word", "translation", "phonetic", "definition", "pos", "tag", "example")
SUPPORTED_TAGS = {"zk", "gk", "cet4", "cet6", "ky", "toefl", "ielts", "gre"}
WORD_RE = re.compile(r"^[A-Za-z][A-Za-z'.-]*$")
TAG_SPLIT_RE = re.compile(r"[;,|\s]+")
HTML_RE = re.compile(r"<[^>]*>")
ESCAPED_WS_RE = re.compile(r"\\[rnt]")
WS_RE = re.compile(r"[\t\r\n ]+")


def clean(value: str) -> str:
    value = html.unescape(value or "")
    value = HTML_RE.sub("", value)
    value = ESCAPED_WS_RE.sub(" ", value)
    value = value.replace("\uFFFD", " ")
    return WS_RE.sub(" ", value).strip()


def tags(value: str) -> list[str]:
    return sorted({token.lower() for token in TAG_SPLIT_RE.split(value or "") if token.strip()})


def valid_word(word: str) -> bool:
    return bool(WORD_RE.fullmatch(word)) and 1 <= len(word) <= 40


def normalize_entry(row: dict[str, str], source: str = "ecdict") -> dict[str, str] | None:
    word = clean(row.get("word", "")).lower()
    translation = clean(row.get("translation", ""))
    definition = clean(row.get("definition", ""))
    if not valid_word(word) or not translation:
        return None
    return {
        "word": word,
        "translation": translation,
        "phonetic": clean(row.get("phonetic", "")),
        "definition": definition,
        "pos": clean(row.get("pos", "")),
        "tag": ";".join(tags(row.get("tag", ""))),
        "example": clean(row.get("example", "")),
        "source": source,
    }


def read_asset(path: Path) -> list[dict[str, str]]:
    with path.open("r", encoding="utf-8", newline="") as handle:
        rows = csv.DictReader(handle)
        result: list[dict[str, str]] = []
        seen: set[str] = set()
        for raw in rows:
            entry = normalize_entry(raw)
            if entry and entry["word"] not in seen:
                result.append(entry)
                seen.add(entry["word"])
        return result


def read_upstream(path: Path) -> dict[str, dict[str, str]]:
    merged: dict[str, dict[str, str]] = {}
    with path.open("r", encoding="utf-8", newline="") as handle:
        for raw in csv.DictReader(handle):
            entry = normalize_entry(raw)
            if entry is None:
                continue
            previous = merged.get(entry["word"])
            if previous is None:
                merged[entry["word"]] = entry
                continue
            # ECDICT has occasional duplicate spellings. Preserve the richest
            # fields and union tags so exam membership is never lost.
            previous["tag"] = ";".join(sorted(set(tags(previous["tag"])) | set(tags(entry["tag"]))))
            for field in ("translation", "phonetic", "definition", "pos", "example"):
                if len(entry[field]) > len(previous[field]):
                    previous[field] = entry[field]
    return merged


def numeric_rank(value: str) -> int:
    try:
        rank = int(value)
    except (TypeError, ValueError):
        return 10**9
    return rank if rank > 0 else 10**9


def candidate_key(entry: dict[str, str], raw: dict[str, str]) -> tuple[int, int, int, int, int, str]:
    entry_tags = set(tags(entry["tag"]))
    is_exam = 0 if entry_tags & SUPPORTED_TAGS else 1
    has_oxford = 0 if clean(raw.get("oxford", "")) not in {"", "0"} else 1
    has_collins = 0 if clean(raw.get("collins", "")) not in {"", "0"} else 1
    bnc = numeric_rank(raw.get("bnc", ""))
    frq = numeric_rank(raw.get("frq", ""))
    return (is_exam, has_oxford, has_collins, min(bnc, frq), max(bnc, frq), entry["word"])


def write_asset(path: Path, entries: list[dict[str, str]]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", encoding="utf-8", newline="") as handle:
        writer = csv.DictWriter(handle, fieldnames=OUTPUT_FIELDS, lineterminator="\n")
        writer.writeheader()
        writer.writerows({field: entry.get(field, "") for field in OUTPUT_FIELDS} for entry in entries)


def build(source: Path, asset: Path, target_count: int) -> tuple[list[dict[str, str]], list[dict[str, str]]]:
    if not source.is_file():
        raise FileNotFoundError(f"ECDICT source not found: {source}")
    if not asset.is_file():
        raise FileNotFoundError(f"baseline asset not found: {asset}")

    baseline = read_asset(asset)
    if len(baseline) > target_count:
        raise ValueError(f"baseline has {len(baseline):,} entries, above target {target_count:,}")
    upstream = read_upstream(source)

    selected: list[dict[str, str]] = []
    selected_words: set[str] = set()
    for entry in baseline:
        selected.append(entry)
        selected_words.add(entry["word"])

    # The baseline is authoritative for existing rows. For new rows, include
    # every supported exam tag before ranking general-purpose vocabulary.
    candidates = [
        entry
        for word, entry in upstream.items()
        if word not in selected_words
        and (
            set(tags(entry["tag"])) & SUPPORTED_TAGS
            or (entry["phonetic"] and entry["definition"])
        )
    ]
    raw_rows: dict[str, dict[str, str]] = {}
    with source.open("r", encoding="utf-8", newline="") as handle:
        for raw in csv.DictReader(handle):
            word = clean(raw.get("word", "")).lower()
            if word not in raw_rows:
                raw_rows[word] = raw
    candidates.sort(key=lambda entry: candidate_key(entry, raw_rows.get(entry["word"], {})))
    selected.extend(candidates[: target_count - len(selected)])

    if len(selected) != target_count:
        raise ValueError(f"upstream only supplied {len(selected):,} usable entries; need {target_count:,}")
    if len({entry["word"] for entry in selected}) != target_count:
        raise ValueError("selected asset contains duplicate words")
    return selected, baseline


def validate(entries: list[dict[str, str]], baseline: list[dict[str, str]], target_count: int) -> None:
    if len(entries) != target_count:
        raise AssertionError(f"expected {target_count:,} entries, got {len(entries):,}")
    words = [entry["word"] for entry in entries]
    if len(set(words)) != len(words):
        raise AssertionError("duplicate word in asset")
    if not all(valid_word(word) for word in words):
        raise AssertionError("asset contains a non-English word form")
    if not all(entry["translation"] for entry in entries):
        raise AssertionError("asset contains an entry without Chinese translation")
    baseline_words = {entry["word"] for entry in baseline}
    if not baseline_words.issubset(set(words)):
        missing = sorted(baseline_words - set(words))[:10]
        raise AssertionError(f"asset dropped baseline entries: {missing}")
    for tag in SUPPORTED_TAGS:
        count = sum(tag in set(tags(entry["tag"])) for entry in entries)
        if count == 0:
            raise AssertionError(f"asset has no entries for supported tag {tag}")


def stats_line(entries: list[dict[str, str]]) -> str:
    counts = {
        tag: sum(tag in set(tags(entry["tag"])) for entry in entries)
        for tag in sorted(SUPPORTED_TAGS)
    }
    cet6_ky = sum(bool(set(tags(entry["tag"])) & {"cet6", "ky"}) for entry in entries)
    rendered = ", ".join(f"{tag}={count:,}" for tag, count in counts.items())
    return f"{rendered}, cet6_or_ky={cet6_ky:,}"


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", type=Path, default=DEFAULT_SOURCE)
    parser.add_argument("--asset", type=Path, default=DEFAULT_ASSET)
    parser.add_argument("--target-count", type=int, default=40_000)
    parser.add_argument("--check", action="store_true", help="validate the current asset without rewriting it")
    args = parser.parse_args()

    if args.check:
        entries = read_asset(args.asset)
        baseline = entries if len(entries) == args.target_count else read_asset(args.asset)
        validate(entries, baseline, args.target_count)
        print(f"OK: {args.asset} contains {len(entries):,} unique entries")
        print(stats_line(entries))
        return 0

    entries, baseline = build(args.source, args.asset, args.target_count)
    validate(entries, baseline, args.target_count)
    write_asset(args.asset, entries)
    print(f"Wrote {len(entries):,} entries to {args.asset}")
    print(stats_line(entries))
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except (AssertionError, FileNotFoundError, ValueError) as error:
        print(f"ERROR: {error}", file=sys.stderr)
        raise SystemExit(1)
