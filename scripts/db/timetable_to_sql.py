"""폴더 안의 종합강의시간표 엑셀을 모두 읽어 정보통신공학과 강의 import SQL을 출력한다. DB에는 접속하지 않는다.

  pip install openpyxl
  python3 scripts/db/timetable_to_sql.py <엑셀 폴더> > scripts/db/timetable.sql

새 학기는 엑셀을 폴더에 추가하고 다시 실행하면 된다. 학기는 엑셀 제목에서 읽고, 가장 최근 학기만 active=true가 된다.
표에 없는 값(처음 보는 이수구분 등)이 나오면 짐작해서 넣지 않고 오류로 멈춘다.
"""
import re
import sys
from pathlib import Path

import openpyxl

DEPARTMENT = "정보통신공학과"
# 이보다 오래된 학기의 엑셀은 폴더에 있어도 넣지 않는다. 새 과목은 없고 지금은 맡지 않는 과목+교수 조합만 늘어난다
FIRST_TERM = (2023, "SECOND")
GRADES = {"1": "FIRST", "2": "SECOND", "3": "THIRD", "4": "FOURTH"}
CREDITS = {1: "FIRST", 2: "SECOND", 3: "THIRD", 4: "FOURTH"}
COURSE_TYPES = {"전공기초": "MAJOR_FOUNDATION", "전공핵심": "MAJOR_CORE", "전공심화": "MAJOR_ADVANCED"}
EVALUATIONS = {"절대평가": "ABSOLUTE", "상대평가": "RELATIVE"}
# 엑셀의 "수업유형" 열. 2024-2까지의 자료에는 없어서 NULL로 넣는다
ONLINE = {
    "강의(이론)": "OFFLINE", "실험실습": "OFFLINE", "이론실험실습": "OFFLINE",
    "온라인혼합형강좌": "BLENDED_LEARNING", "e-Learning": "ONLINE",
}
DAYS = "월화수목금토일"


def excluded(name):
    return name.startswith("현장교육.실습") or name in ("RISE", "대학수학(1)", "대학수학(2)")


def course_time(raw):
    """' [07-104:수(7-8A)] [07-111:화(5B-6)]' -> '화 5B-6 / 수 7-8A' (강의실은 저장할 컬럼이 없어 뺀다)"""
    slots = []
    for block in re.findall(r"\[([^\]]*)\]", raw):
        for slot in block.split(":", 1)[1].split(","):
            match = re.fullmatch(r"([월화수목금토일])((?:\([^()]+\))+)", slot)
            if not match:
                raise ValueError(f"해석할 수 없는 시간표: {raw}")
            slots.append((match[1], ",".join(re.findall(r"\(([^()]+)\)", match[2]))))
    if not slots:
        raise ValueError(f"시간표가 비어 있음: {raw!r}")
    slots.sort(key=lambda slot: DAYS.index(slot[0]))
    return " / ".join(f"{day} {periods}" for day, periods in slots)


def collected_course_time(raw):
    """'목 7-8A(07-104) 화 2B-3(07-417)' -> '화 2B-3 / 목 7-8A'"""
    slot = r"([월화수목금토일])((?: \d+[AB]?(?:-\d+[AB]?)?)+) ?\([^()]+\) ?"
    if not re.fullmatch(f"(?:{slot})+", raw):
        raise ValueError(f"해석할 수 없는 시간표: {raw}")
    slots = sorted(re.findall(slot, raw), key=lambda found: DAYS.index(found[0]))
    return " / ".join(f"{day} {','.join(periods.split())}" for day, periods in slots)


def quote(value):
    return "NULL" if value is None else "'" + value.replace("'", "''") + "'"


def term_of(year, half):
    return int(year), "FIRST" if half == "1" else "SECOND"


def read(path):
    """엑셀 하나에서 {(학년도, 학기): 값 목록}을 읽는다."""
    rows = list(openpyxl.load_workbook(path).worksheets[0].iter_rows(values_only=True))
    start = next(i for i, row in enumerate(rows) if "학수번호" in row)
    header = rows[start]
    # 학교 엑셀을 구하지 못한 학기를 에브리타임에서 옮겨 적은 파일. 우리 학과만 있고, 행마다 학기가 적혀 있다
    collected = "학기" in header
    title = None if collected else re.search(r"(20\d\d)(?:학년도 |-)([12])학기", str(rows[0][0]))
    if not collected and not title:
        raise ValueError(f"제목에서 학기를 읽을 수 없음: {path.name}")
    if title and term_of(*title.groups()) < FIRST_TERM:
        return {}

    terms = {}
    for row in (dict(zip(header, r)) for r in rows[start + 1:]):
        if not collected and row["학과(부)"] != DEPARTMENT or excluded(row["교과목명"]):
            continue
        number = row["학수번호"]
        if not re.fullmatch(r"\w{7}\d{3}", number):
            raise ValueError(f"학수번호 형식이 다름: {number}")
        year, half = re.fullmatch(r"(20\d\d)-([12])", row["학기"]).groups() if collected else title.groups()
        time = collected_course_time(row["시간표(강의실)"]) if collected \
            else course_time(row.get("시간표(교시)") or row["시간표"])
        terms.setdefault(term_of(year, half), []).append((
            number[:7], number[7:], row["교과목명"].strip(), row["담당교수"].strip(),
            GRADES[str(row["학년"])], CREDITS[int(row["학점"])], time, COURSE_TYPES[row["이수구분"]],
            EVALUATIONS[row["성적평가"]] if "성적평가" in header else None,
            ONLINE[row["수업유형"]] if "수업유형" in header else None,
        ))
    return terms


def main(folder):
    terms = {}
    for path in sorted(Path(folder).glob("[!~]*.xlsx")):
        for term, values in read(path).items():
            if term in terms:
                raise ValueError(f"같은 학기가 다른 엑셀에도 있음: {path.name} {term}")
            terms[term] = values
    if not terms:
        raise SystemExit(f"엑셀이 없습니다: {folder}")
    latest = max(terms)  # 같은 연도면 FIRST < SECOND

    lines = [
        f"    ({year}, {quote(semester)}, {'TRUE' if (year, semester) == latest else 'FALSE'}, "
        + ", ".join(map(quote, value)) + ")"
        for (year, semester), values in sorted(terms.items()) for value in values
    ]
    summary = ", ".join(f"{y}-{1 if s == 'FIRST' else 2}({len(v)})" for (y, s), v in sorted(terms.items()))

    print(f"""-- {DEPARTMENT} 학기별 분반 {len(lines)}개: {summary}
-- 현장실습·RISE·대학수학은 제외했다. scripts/db/timetable_to_sql.py로 생성했으니 직접 고치지 않는다.
-- course-offering-section-migration.sql을 먼저 실행해야 한다. 다시 실행해도 행이 늘지 않는다.
BEGIN;

CREATE TEMP TABLE timetable (
    academic_year INT, semester TEXT, active BOOLEAN,
    course_code TEXT, section TEXT, course_name TEXT, professor_name TEXT, grade TEXT, credits TEXT,
    course_time TEXT, course_type TEXT, evaluation_type TEXT, is_online TEXT
) ON COMMIT DROP;

INSERT INTO timetable VALUES
{(","+chr(10)).join(lines)};

-- 엑셀에는 교수 이름만 있어서, 같은 이름이 둘 이상이면 누구인지 알 수 없다.
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM professor WHERE professor_name IN (SELECT professor_name FROM timetable)
        GROUP BY professor_name HAVING COUNT(*) > 1
    ) THEN
        RAISE EXCEPTION '이름이 같은 교수가 있어 강의를 연결할 수 없습니다.';
    END IF;
END
$$;

INSERT INTO professor (professor_name)
SELECT DISTINCT t.professor_name FROM timetable t
WHERE NOT EXISTS (SELECT 1 FROM professor p WHERE p.professor_name = t.professor_name)
ORDER BY 1;

INSERT INTO course (course_code, course_name, active)
SELECT DISTINCT course_code, course_name, FALSE FROM timetable ORDER BY 1
ON CONFLICT (course_code) DO NOTHING;

INSERT INTO course_offering (
    course_id, professor_id, academic_year, semester, section, grade, credits,
    course_time, course_type, evaluation_type, is_online, active
)
SELECT c.course_id, p.professor_id, t.academic_year, t.semester, t.section, t.grade, t.credits,
       t.course_time, t.course_type, t.evaluation_type, t.is_online, t.active
FROM timetable t
JOIN course c ON c.course_code = t.course_code
JOIN professor p ON p.professor_name = t.professor_name
ORDER BY t.academic_year, t.semester, t.course_code, t.section
ON CONFLICT (course_id, professor_id, academic_year, semester, section) DO UPDATE SET
    grade = EXCLUDED.grade, credits = EXCLUDED.credits, course_time = EXCLUDED.course_time,
    course_type = EXCLUDED.course_type, evaluation_type = EXCLUDED.evaluation_type,
    is_online = EXCLUDED.is_online, active = EXCLUDED.active;

UPDATE course c SET active = EXISTS (
    SELECT 1 FROM course_offering o WHERE o.course_id = c.course_id AND o.active
)
WHERE c.course_code IN (SELECT course_code FROM timetable);

COMMIT;""")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit(__doc__)
    main(sys.argv[1])
