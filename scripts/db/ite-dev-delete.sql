-- 임시 과목(ITE-DEV-*)과 그 개설 강의를 지운다. ite-dev-usage-check.sql로 후기·자료가 0건인지 먼저 확인한다.
-- 후기나 자료가 하나라도 연결돼 있으면 FK 위반으로 전체가 취소되고 아무것도 지워지지 않는다.
-- 임시 과목을 뺀 data.sql이 배포된 뒤에 실행한다. 그 전에는 서버가 재시작할 때 다시 들어간다.
BEGIN;

DELETE FROM course_offering
WHERE course_id IN (SELECT course_id FROM course WHERE course_code LIKE 'ITE-DEV-%');

DELETE FROM course WHERE course_code LIKE 'ITE-DEV-%';

COMMIT;
