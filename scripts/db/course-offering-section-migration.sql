-- course_offering에 분반을 추가하고, 엑셀에 없는 값(과목 설명, 교수 소개, 성적평가, 수업 방식)을 비워둘 수 있게 한다.
-- 새 코드를 배포하기 직전에 실행한다. 컬럼이 없으면 서버는 뜨지만 강의 조회가 500이 된다. 다시 실행해도 안전하다.
BEGIN;

ALTER TABLE course_offering ADD COLUMN IF NOT EXISTS section VARCHAR(3);

-- 분반을 저장하지 않던 때의 행은 실제 분반을 알 수 없다. 임시 시드(ITE-DEV-*)만 001로 채우고, 그 밖의 행이 있으면 중단한다.
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM course_offering o JOIN course c USING (course_id)
        WHERE o.section IS NULL AND c.course_code NOT LIKE 'ITE-DEV-%'
    ) THEN
        RAISE EXCEPTION '임시 시드가 아닌 개설 강의가 있습니다. 실제 분반을 확인해 section을 먼저 채워야 합니다.';
    END IF;
END
$$;

UPDATE course_offering SET section = '001' WHERE section IS NULL;

ALTER TABLE course_offering
    ALTER COLUMN section SET NOT NULL,
    DROP CONSTRAINT IF EXISTS uk_course_offering;
ALTER TABLE course_offering
    ADD CONSTRAINT uk_course_offering
        UNIQUE (course_id, professor_id, academic_year, semester, section);

ALTER TABLE course_offering
    ALTER COLUMN evaluation_type DROP NOT NULL,
    ALTER COLUMN is_online DROP NOT NULL;
ALTER TABLE course ALTER COLUMN course_detail DROP NOT NULL;
ALTER TABLE professor ALTER COLUMN professor_detail DROP NOT NULL;

COMMIT;
