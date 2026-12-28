# course 도메인 아키텍처

전공 수업(course) 도메인의 설계 배경과 현재 구현 상태를 담은 문서. 이 도메인 코드를 만지는 작업을 마칠 때마다 최신화한다.

## 배경 — 왜 Course/CourseOffering을 분리했는가

기존에는 `Course` 테이블 하나에 과목 정보(이름, 코드, 설명)와 학기별 정보(교수, 학년, 시간표, 학점, 평가방식 등)가 전부 섞여 있었다. 이 구조로 "매 학기 과목 정보를 새로 넣는다"를 하려면 두 가지 방법뿐이었다:

1. 매 학기 기존 행을 DELETE하고 새로 INSERT — **`course_review`가 courseId를 FK로 참조하므로, 과목을 지우는 순간 그 과목에 달린 수업 후기가 전부 고아가 되거나 CASCADE로 삭제된다.** 서비스 핵심 가치인 "누적된 강의 후기"가 학기마다 초기화되는 셈.
2. 매 학기 새 courseId로 계속 INSERT만 함 — 같은 과목("데이터베이스" 등)이 학기마다 다른 courseId를 갖게 되어, 후기가 학기별로 쪼개지고 필터(학점별 후기 보기)가 무의미해짐.

### 실제 데이터로 검증한 사실

인천대 종합강의시간표(2025-2학기, 2026-2학기) 엑셀을 비교한 결과:

- **학수번호 앞자리(과목코드)는 연도가 바뀌어도 유지된다.** 예: "C언어"는 두 학기 모두 `0010086`.
- **학수번호 뒷자리(분반 번호)는 학기마다 재배정된다.** 예: `0010086004`가 2025-2엔 한재현 교수님, 2026-2엔 허혜선 교수님으로 바뀜.

즉 **학수번호 전체(분반 포함)를 과목/리뷰 식별자로 쓰면, 분반 번호가 바뀌는 순간 엉뚱한 교수님한테 과거 후기가 연결되는 사고**가 난다. 앞자리 과목코드만 안정적인 식별자로 쓸 수 있다.

### 참고 — inu-appcenter/inu-portal-server (INTIP)

동일한 문제를 실제로 겪고 있는 오픈소스 프로젝트를 확인했다. `Course`(과목, `courseCode`/`(title,department)` unique, `active` boolean으로 soft-delete)와 `CourseOffering`(학기별 개설, `course_id`+`professor_id`+`semester_id` 조합, unique 제약이 `(semester_id, subject_number)`)으로 테이블을 분리해두었다 — 학수번호가 학기 안에서만 유일하다는 걸 스키마로 명시한 것. 저희도 같은 방향으로 가되, 학교 API 연동용 원본 필드(dept_code 등 20여 개)는 들고 오지 않고 실제 쓰는 필드만 남겼다.

## 설계

```
Course (과목 자체, 학기 안 타는 정보)
 ├─ courseId       PK
 ├─ courseCode     UNIQUE  ─ 학수번호 앞자리(과목코드)
 ├─ courseName
 ├─ courseDetail   null 허용 (엑셀에 설명이 없음)
 └─ active         이번 학기 개설 안 되면 false. DELETE는 하지 않는다 (후기가 courseId를 참조).
 └─ hidden         관리자가 숨긴 과목. active와 뜻이 달라 따로 둔다 (#221)

CourseOffering (학기별 분반, 학기마다 값이 바뀌는 정보)
 ├─ courseOfferingId  PK
 ├─ course            FK -> Course
 ├─ professor         FK -> Professor
 ├─ academicYear      예: 2026
 ├─ semester          FIRST | SUMMER | SECOND | WINTER
 ├─ section           분반. 학수번호 뒤 3자리 (예: 001)
 ├─ grade / credits / courseTime / courseType / evaluationType / isOnline
 ├─ active            지난 학기 개설이면 false. 목록은 이 값으로 숨기지 않음
 └─ UNIQUE(course, professor, academicYear, semester, section)
     -> 같은 학기의 같은 분반을 또 넣으면 새 행이 아니라 기존 행을 갱신

CourseReview (후기 작성 당시 수강 정보)
 ├─ course        FK -> Course      (학기 안 타는 리뷰 대상 축 1)
 ├─ professor     FK -> Professor   (리뷰 대상 축 2)
 ├─ academicYear  작성자가 수강한 연도 (YEAR_2023~YEAR_2027)
 ├─ semester      작성자가 수강한 학기 (1학기·여름·2학기·겨울)
 └─ UNIQUE(user, course, professor)
```

**왜 리뷰가 `CourseOffering`이 아니라 `Course` + `Professor`를 직접 참조하는가**: `CourseOffering`은 매 학기 import 로직이 갱신/재생성할 수 있는 행이다. 만약 리뷰가 `CourseOffering`을 참조하면, 그 학기 개설이 사라지는 순간(=행이 비활성화되거나 다음 학기 데이터로 갱신되는 순간) 리뷰 연결이 애매해진다. `Course`+`Professor` 조합은 두 엔티티 모두 안정적인 PK를 가진, 학기 churn의 영향을 받지 않는 축이라 리뷰가 영구적으로 붙을 수 있다.

## API 영향

- `GET /api/courses` — 분반과 학기를 합쳐 **과목+교수당 한 줄** 응답. 대표 값은 가장 최근 학기의 첫 분반이고, 지난 학기에만 열린 강의도 나온다(`active`로 거르지 않음). 전체 개수도 묶은 뒤 기준이다. 후기 단위(과목+교수)와 같아 `(courseId, professorId)`가 한 줄의 식별자다. `courseId`는 Course의 안정적인 id라서, 이 값으로 상세/후기 조회를 계속 이어갈 수 있다. (기존엔 목록 응답에 courseId가 아예 없던 버그가 있었음 — 이번에 같이 해결됨)
  - 선택 쿼리 파라미터 `keyword`로 강의명·교수명 부분 일치 또는 초성 검색. 공백을 무시하며 빈 검색어에는 선택한 필터만 적용한다.
  - `sort=name`(기본)은 과목명 오름차순, `sort=rating`은 `(course, professor)` 후기 평균 평점 내림차순으로 DB에서 정렬한 뒤 페이징한다. 평점이 같으면 과목명·교수명·개설 ID 순으로 정렬한다.
- `GET /api/courses/{courseId}` — Course 기본 정보 + 그 과목의 모든 `CourseOffering`(지난 학기 포함, 분반별 교수/시간표/학점 등)을 최근 학기부터 반환.
- `POST /api/courses/{courseId}/reviews` — `academicYear`, `semester`는 작성자가 선택한 수강 시기로 후기에 저장하고 개설 이력과 대조하지 않는다. 단, 엉뚱한 과목·교수 조합을 막기 위해 해당 교수가 과목을 담당한 이력은 확인한다. 연도·학기는 후기 조회 필터나 중복 기준에도 사용하지 않는다.
  - 로그인 필요 — `SecurityConfig`에서 **POST만** `authenticated()` (조회 GET은 공개). 컨트롤러 null 체크 대신 여기서 막아야 토큰 없는 잘못된 요청이 400이 아니라 401이 된다.
  - 요청 DTO(`ReviewCreateReqDto`)에 엔티티와 같은 필수·길이 검증 + `@Valid` → 누락 시 500이 아니라 400(`errors`에 필드) (#105).
  - 같은 `(user, course, professor)`로 이미 썼으면 수강 시기가 달라도 서비스 사전 확인에서 409 `DUPLICATE_COURSE_REVIEW`.
  - 화면에 있는 평가 항목만 저장한다: 별점, 후기 내용, 학점 기준, 조모임 빈도, 시험 횟수, 과제·퀴즈 빈도, 출결 방식.
  - 출결은 안함(`NONE`), 전자출결(`ELECTRONIC`), 호명출석(`ROLL_CALL`), 기타(`OTHER`) 중 하나를 선택한다. 요약 동률 시 기타 → 안함 → 전자출결 → 호명출석 순으로 선택한다.
  - 기존 6종 출결 DB는 배포 전 백업 후 쓰기를 중지하고 [출결 전용 SQL](../scripts/db/course-review-attendance-migration.sql)을 실행한다. 과제·퀴즈 확인, 온라인 수강 기록, 여러 방식 병행은 기타로 통합된다.
- `GET /api/courses/{courseId}/reviews?professorId={professorId}` — 요약과 동일하게 과목과 교수 ID를 모두 지정한다. 세 정렬 모두 해당 조합의 후기만 반환하며 후기가 없으면 빈 배열을 반환한다 (#216). 비로그인도 조회할 수 있다. 로그인했으면 내 후기에 `isMine=true`를 주고 정렬과 상관없이 맨 위에 둔다. 후기는 익명이라 작성자 ID·학번·닉네임은 응답에 넣지 않는다 (#209).
- `GET /api/courses/{courseId}/reviews/summary?professorId=` — 과목·교수별 후기 3개 이상이면 평점과 순서형 평가 항목의 평균·라벨을 반환한다. 라벨은 원래 평균으로 결정하고 응답 숫자만 소수 첫째 자리로 반올림한다. 출결은 최빈값이며 동률이면 한글 표시명의 가나다순으로 선택한다. 3개 미만이면 `summaryAvailable=false`다.

## 구현 상태

- [x] 홈 인기 강의는 활성 개설 과목·교수 조합별로 후기 5개 이상을 집계한다. 평균 평점, 후기 수 내림차순과 과목명·과목 ID·교수 ID 오름차순으로 최대 4개를 반환한다. 개설 행이 여러 개면 가장 작은 활성 개설 ID의 학점과 이수 구분을 사용한다.
- 서버 인스턴스별로 결과를 1시간 캐시하며 후기 작성·수정·삭제 커밋 후 비운다. 더보기는 기존 평점순 목록을 사용한다.

- [x] `Course` / `CourseOffering` 엔티티 분리
- [x] `CourseRepository`, `CourseOfferingRepository`
- [x] `GET /api/courses`, `GET /api/courses/{courseId}` — 새 구조로 마이그레이션, 로컬에서 응답 확인 완료
- [x] `GET /api/courses?keyword=` — 강의명·교수명 부분 일치 검색(공백 무시, 최대 50자)
- [x] `GET /api/courses?keyword=` — 강의명·교수명 초성 검색
- [x] `GET /api/courses?page=&size=` — DB 페이징 및 `totalElements`, `totalPages`, `hasNext` 응답
- [x] `GET /api/courses?grade=&category=&credit=&professorId=` — 과목·교수별 대표 분반에서 지정한 조건을 모두 만족하는 강의만 조회. 검색·정렬·페이징과 함께 적용하며 생략하거나 빈 조건은 무시한다.
- [x] `GET /api/courses/filters` — 홈·검색 공용 학년, 이수구분, 학점 선택지와 지난 학기를 포함한 전체 개설 이력의 담당 교수 목록(교수 ID별 한 번) 조회
- [x] `GET /api/courses?sort=name|rating` — 과목명순(기본)·평균 평점순 정렬
- [x] `CourseReview`에 `professor` FK 추가, unique 제약 `(user, course, professor)` 적용
- [x] `POST .../reviews`에 `professorId` 검증 로직 추가 (컴파일/단위테스트만 확인, **실제 로그인 붙여서 수동 테스트는 아직 안 함**)
- [x] 후기 작성 시 수강 연도·학기 검증 및 저장, 후기 조회 응답에 포함
- [x] 후기 작성 화면에 맞춰 평가 항목 단순화 및 후기 최대 길이 1000자로 변경
  - 기존 PostgreSQL 테이블은 [`scripts/db/course-review-form-migration.sql`](../scripts/db/course-review-form-migration.sql) 적용 필요. 기존 후기가 있으면 수강 시기를 임의 추정하지 않고 마이그레이션을 중단한다.
- [x] 강의평 작성 요청 검증·중복 작성 409 (#105) — 통합 테스트 `CourseReviewCreateIntegrationTest`
- [x] 교수별 강의평 요약 API — 평균·출결 최빈값·후기 3개 미만 미노출
- [x] 엔티티 검증 실패(`ConstraintViolationException`)를 400 → 500으로 전환 (#139) — 입력 검증은 요청 DTO가 맡고, 엔티티 검증 실패는 서버 버그로 본다
- [x] `data.sql`을 새 스키마(course + course_offering)로 재작성
- [x] 분반 저장, 목록을 과목+교수로 묶기 — 통합 테스트 `CourseSectionGroupingIntegrationTest`
- [x] 종합강의시간표 import — [`timetable_to_sql.py`](../scripts/db/timetable_to_sql.py)가 폴더 안의 엑셀을 모두 읽어 [`timetable.sql`](../scripts/db/timetable.sql) 하나를 만들고, 사람이 확인한 뒤 실행한다
  - 넣은 학기: 2023-2부터 2026-2까지 7개 학기(여름·겨울학기 제외). 더 오래된 학기는 새 과목이 없고 지금은 맡지 않는 과목+교수 조합만 늘어나 넣지 않는다. **2023-2, 2024-1, 2024-2는 학교 엑셀을 구하지 못해 에브리타임을 보고 옮겨 적은 자료다** (학교 공식 자료 아님)
  - 새 학기는 엑셀을 폴더에 추가해 SQL을 다시 만들고 실행한다. 가장 최근 학기만 `active=true`가 된다
  - 엑셀 원본은 레포(공개)에 올리지 않는다
  - 정보통신공학과만 넣는다. 현장실습·RISE·대학수학(1)(2)는 제외한다. 시간표는 요일·교시만 저장하고 강의실은 저장하지 않는다
  - 실행 순서: [`course-offering-section-migration.sql`](../scripts/db/course-offering-section-migration.sql) → 새 코드 배포 → [`timetable.sql`](../scripts/db/timetable.sql). 새 코드를 먼저 띄우면 서버와 헬스 체크는 정상이지만 `section` 컬럼이 없어 강의 조회가 500이 된다
  - 새로 만든 DB에는 강의가 없다. `data.sql`은 교수 8명만 넣으므로 `timetable.sql`을 직접 실행한다
- [ ] 운영 DB에 위 SQL 적용
- [x] 임시 과목 `ITE-DEV-*`를 `data.sql`에서 제거
- [ ] 운영 DB의 `ITE-DEV-*` 삭제 — 새 코드 배포 뒤 [`ite-dev-usage-check.sql`](../scripts/db/ite-dev-usage-check.sql)로 후기·자료가 0건인지 확인하고 [`ite-dev-delete.sql`](../scripts/db/ite-dev-delete.sql)을 실행한다. 먼저 지우면 이전 `data.sql`이 재시작 때 다시 넣는다
- [x] 관리자 강의 등록·수정·숨김 API (#221, `AdminCourseController`). 쓰지 않던 `CourseCreateReqDto`/`CourseUpdateReqDto`는 지웠다
  - 숨김은 `Course.hidden`을 쓴다. `Course.active`는 시간표 import가 "이번 학기 개설 여부"로 쓰고 있어서, 이 값으로 숨기면 지난 학기에만 열린 과목이 모두 사라진다
  - 등록·수정한 분반의 `CourseOffering.active`는 이미 active인 개설보다 이전 학기면 `false`다. 새 학기를 등록해도 지난 학기를 자동으로 내리지 않는다 (시간표 import가 정리)
  - 시간표 SQL을 다시 실행하면 시간표에 있는 분반의 값은 엑셀 기준으로 돌아가고, 관리자가 교수·학기·분반을 바꾼 행은 원래 분반이 새로 추가된다. `hidden`은 유지된다
- [ ] "이번 학기가 몇 학기인지" 판단 로직 — 지금은 `CourseOffering.active` 플래그를 수동/import 시점에 맞춰 관리한다고 가정. 별도의 "현재 학기" 개념(설정값 or Semester 테이블)은 아직 없음.
- [ ] `GET /api/courses/{courseId}/reviews`의 불필요한 인증 체크 버그는 course 도메인이 아니라 course-review 쪽 이슈라 [docs/bugs.md](bugs.md)에 별도로 기록함.
- [ ] **`data.sql` 시딩 전략은 실 서비스 전에 반드시 바꿔야 함.** 지금은 서버가 뜰 때마다
      `course_review`/`course_offering`/`course`/`professor`를 통째로 DELETE 후 재삽입하는데
      (개발 편의용), 이건 실제 유저가 작성한 `course_review`가 쌓인 뒤에 그대로 배포하면
      재기동할 때마다 그 후기가 전부 날아간다. 후보:
      1. `spring.sql.init.mode`를 프로필별로 분리(`local: always`, `prod: never`) — 가장 간단
      2. Flyway/Liquibase 같은 버전 관리형 마이그레이션 도구로 교체 — 한 번 실행된 시딩은 재실행 안 됨
      3. 교수/과목 데이터를 `data.sql` 대신 ADMIN 전용 API로 등록·관리 (6번 권한 관리 작업과 연결)
      운영 배포를 준비하는 시점에 최소 1번은 반드시 적용할 것.

## 참고 파일

- [Course.java](../src/main/java/com/inu/jeongbobada/domain/course/entity/Course.java)
- [CourseOffering.java](../src/main/java/com/inu/jeongbobada/domain/course/entity/CourseOffering.java)
- [CourseService.java](../src/main/java/com/inu/jeongbobada/domain/course/service/CourseService.java)
- [CourseReview.java](../src/main/java/com/inu/jeongbobada/domain/courseReview/entity/CourseReview.java)
- [CourseReviewService.java](../src/main/java/com/inu/jeongbobada/domain/courseReview/service/CourseReviewService.java)
