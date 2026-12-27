-- 임시 과목(ITE-DEV-*)에 연결된 데이터 수. 조회만 한다.
-- 후기나 자료가 하나라도 있으면 과목을 지우기 전에 실제 과목으로 옮길지 정해야 한다.
SELECT c.course_id, c.course_code, c.course_name,
       (SELECT COUNT(*) FROM course_review r WHERE r.course_id = c.course_id) AS reviews,
       (SELECT COUNT(*) FROM course_material m WHERE m.course_id = c.course_id) AS materials,
       (SELECT COUNT(*) FROM course_offering o WHERE o.course_id = c.course_id) AS offerings
FROM course c
WHERE c.course_code LIKE 'ITE-DEV-%'
ORDER BY c.course_code;
