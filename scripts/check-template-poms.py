"""核对模板的 Maven 聚合工程和实际子模块。只解析 XML，不执行 Maven。"""

import json
from pathlib import Path
import sys
import xml.etree.ElementTree as ET


MAVEN = "http://maven.apache.org/POM/4.0.0"
NS = {"": MAVEN}


def read_project(path):
    try:
        root = ET.parse(path).getroot()
    except (OSError, ET.ParseError, LookupError, ValueError) as error:
        raise SystemExit(f"无法读取 {path}，{error}") from None
    if root.tag != f"{{{MAVEN}}}project":
        raise SystemExit(f"{path} 缺少 Maven project 根元素")
    return root


def check(backend, expected):
    pom = backend / "pom.xml"
    parent = read_project(pom)
    modules = [node.text.strip() if node.text else "" for node in parent.findall("modules/module", NS)]
    if parent.findtext("packaging", "", NS).strip() != "pom":
        raise SystemExit(f"{pom} 的 packaging 必须为 pom")
    if len(modules) != len(set(modules)) or set(modules) != expected:
        raise SystemExit(f"{pom} 的 modules {modules} 与 template.yaml 的 required_modules {sorted(expected)} 不一致")

    # 只检查项目自身的 artifactId，排除 parent 和 dependencies 中的同名元素。
    coordinates = {key: parent.findtext(key, "", NS).strip() for key in ("groupId", "artifactId", "version")}
    for name in sorted(expected):
        path = backend / name / "pom.xml"
        project = read_project(path)
        artifact = project.findtext("artifactId", "", NS).strip()
        if artifact != name:
            raise SystemExit(f"{path} 的 artifactId 为 {artifact}，预期为 {name}")
        for field, value in coordinates.items():
            if not value or project.findtext(f"parent/{field}", "", NS).strip() != value:
                raise SystemExit(f"{path} 的 parent.{field} 与 {pom} 不一致")

    extra = sorted(p.parent.name for p in backend.glob("sys-*/pom.xml") if p.parent.name not in expected)
    if extra:
        raise SystemExit(f"{pom} 未登记实际模块 {extra}")
    return coordinates


if __name__ == "__main__":
    print(json.dumps(check(Path(sys.argv[1]), set(sys.argv[2:]))))
