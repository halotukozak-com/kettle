#!/usr/bin/env python3
"""Checks POM metadata and published coordinates of a local Maven repository against a documentation table."""

import argparse
import os
import sys
import xml.etree.ElementTree as ET

PLACEHOLDER_MARKERS = ("TODO", "CHANGEME", "example.com", "github.com/kettle/kettle")
TABLE_HEADINGS = ("Gradle artifacts", "Plugins")


def local_name(tag):
    return tag.rsplit("}", 1)[-1]


def child(element, name):
    if element is None:
        return None
    for candidate in element:
        if local_name(candidate.tag) == name:
            return candidate
    return None


def children(element, name):
    if element is None:
        return []
    return [candidate for candidate in element if local_name(candidate.tag) == name]


def text_of(element, name):
    found = child(element, name)
    if found is None or found.text is None:
        return None
    return found.text.strip()


def parse_pom(xml_text):
    try:
        return ET.fromstring(xml_text)
    except ET.ParseError as error:
        raise ValueError(f"malformed POM: {error}") from error


def is_placeholder(value):
    return not value or any(marker in value for marker in PLACEHOLDER_MARKERS)


def check_field(project, name):
    value = text_of(project, name)
    if value is None:
        return [f"{name} is missing"]
    if is_placeholder(value):
        return [f"{name} is empty or a placeholder: '{value}'"]
    return []


def check_scm(project):
    scm = child(project, "scm")
    if scm is None:
        return ["scm is missing"]
    problems = []
    for name in ("url", "connection"):
        value = text_of(scm, name)
        if value is None:
            problems.append(f"scm {name} is missing")
        elif is_placeholder(value):
            problems.append(f"scm {name} is empty or a placeholder: '{value}'")
    return problems


def check_developers(project):
    if not children(child(project, "developers"), "developer"):
        return ["developers is missing or empty"]
    return []


def check_license(project):
    licenses = children(child(project, "licenses"), "license")
    if not licenses:
        return ["license is missing"]
    problems = []
    for entry in licenses:
        for name in ("name", "url"):
            value = text_of(entry, name)
            if value is None or is_placeholder(value):
                problems.append(f"license {name} is missing or a placeholder: '{value or ''}'")
    return problems


def check_group(project, expected_group):
    group = text_of(project, "groupId") or text_of(child(project, "parent"), "groupId")
    if group != expected_group:
        return [f"group is '{group}', expected '{expected_group}'"]
    return []


def check_pom(xml_text, expected_group, require_license):
    project = parse_pom(xml_text)
    problems = check_group(project, expected_group)
    for name in ("name", "description", "url"):
        problems += check_field(project, name)
    problems += check_scm(project)
    problems += check_developers(project)
    if require_license:
        problems += check_license(project)
    return problems


def list_artifacts(repo_dir):
    found = set()
    for current, _, files in os.walk(repo_dir):
        for file_name in files:
            if not file_name.endswith(".pom"):
                continue
            relative = os.path.relpath(current, repo_dir).split(os.sep)
            if len(relative) < 3:
                continue
            *group, artifact, version = relative
            found.add((".".join(group), artifact, version))
    return sorted(found)


def split_row(line):
    cells = [cell.strip() for cell in line.strip().strip("|").split("|")]
    return [cell.strip("`").strip() for cell in cells]


def is_separator(line):
    cells = split_row(line)
    return bool(cells) and all(cell and set(cell) <= set("-: ") for cell in cells)


def heading_text(line):
    stripped = line.strip()
    if not stripped.startswith("#"):
        return None
    return stripped.lstrip("#").strip()


def column_index(header, word):
    for index, cell in enumerate(header):
        if word in cell.lower():
            return index
    raise ValueError(f"table header has no '{word}' column: {'|'.join(header)}")


def parse_table(lines, start, heading):
    index = start
    while index < len(lines) and not lines[index].strip().startswith("|"):
        if heading_text(lines[index]) is not None:
            break
        index += 1
    if index >= len(lines) or not lines[index].strip().startswith("|"):
        raise ValueError(f"no table under heading '{heading}'")
    header = split_row(lines[index])
    if index + 1 >= len(lines) or not is_separator(lines[index + 1]):
        raise ValueError(f"line {index + 2}: expected a table separator after the header")
    group_column = column_index(header, "group")
    artifact_column = column_index(header, "artifact")
    coordinates = set()
    index += 2
    while index < len(lines) and lines[index].strip().startswith("|"):
        cells = split_row(lines[index])
        if len(cells) != len(header) or not cells[group_column] or not cells[artifact_column]:
            raise ValueError(f"line {index + 1}: malformed table row: {lines[index].strip()}")
        coordinates.add((cells[group_column], cells[artifact_column]))
        index += 1
    return coordinates


def parse_coordinates_table(markdown_text):
    lines = markdown_text.splitlines()
    coordinates = set()
    for heading in TABLE_HEADINGS:
        start = next(
            (i + 1 for i, line in enumerate(lines) if heading_text(line) == heading),
            None,
        )
        if start is None:
            raise ValueError(f"heading '{heading}' not found")
        coordinates |= parse_table(lines, start, heading)
    return coordinates


def read_text(path):
    with open(path, encoding="utf-8") as handle:
        return handle.read()


def pom_path(repo_dir, group, artifact, version):
    return os.path.join(repo_dir, *group.split("."), artifact, version, f"{artifact}-{version}.pom")


def compare_coordinates(published, expected):
    problems = []
    for group, artifact in sorted(expected - published):
        problems.append(f"{group}:{artifact}: missing from the repository")
    for group, artifact in sorted(published - expected):
        problems.append(f"{group}:{artifact}: unexpected, not in the documented coordinates")
    return problems


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--repo", required=True, help="Maven repository directory")
    parser.add_argument("--docs", required=True, help="markdown file with the coordinates tables")
    parser.add_argument("--group", required=True, help="expected group of the published artifacts")
    parser.add_argument("--require-license", action="store_true", help="also require a complete license")
    args = parser.parse_args(argv)

    if not os.path.isdir(args.repo):
        print(f"cannot read repository: {args.repo}", file=sys.stderr)
        return 2
    try:
        expected = parse_coordinates_table(read_text(args.docs))
    except (OSError, ValueError) as error:
        print(f"cannot read coordinates from {args.docs}: {error}", file=sys.stderr)
        return 2

    artifacts = list_artifacts(args.repo)
    problems = []
    for group, artifact, version in artifacts:
        path = pom_path(args.repo, group, artifact, version)
        try:
            found = check_pom(read_text(path), args.group, args.require_license)
        except (OSError, ValueError) as error:
            print(f"{group}:{artifact}: cannot read {path}: {error}", file=sys.stderr)
            return 2
        problems += [f"{group}:{artifact}: {problem}" for problem in found]
    published = {(group, artifact) for group, artifact, _ in artifacts}
    problems += compare_coordinates(published, expected)

    for problem in problems:
        print(problem, file=sys.stderr)
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
