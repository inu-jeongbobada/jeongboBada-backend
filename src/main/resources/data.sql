-- 개발용 초기 데이터
-- 교수명과 전공 분야만 넣는다. 강의는 종합강의시간표로 만든 scripts/db/timetable.sql로 넣는다.

-- 이 파일은 서버가 뜰 때마다 실행된다 (spring.sql.init.mode: always). 배포 서버도 마찬가지다.
-- 그래서 기존 데이터를 지우지 않고, 이미 있는 행은 건너뛴다 (ON CONFLICT DO NOTHING).
--   - 예전에는 DELETE 후 다시 넣었는데, 그러면 재시작할 때마다 사용자가 쓴 강의평이 지워지고
--     교수 댓글·연구실처럼 교수를 참조하는 데이터가 있으면 FK 위반으로 기동이 실패했다
--   - 이미 들어간 시드를 이 파일에서 고쳐도 기존 DB에는 반영되지 않는다 (관리자가 고친 값을 덮어쓰지 않기 위해서다).
--     로컬에서 새 시드로 시작하려면 DB를 지우고 다시 띄운다: docker compose down -v && docker compose up -d

INSERT INTO professor (
    professor_id,
    professor_name,
    professor_detail,
    professor_image_url
) VALUES
(1, '우요섭', '한국어 정보처리, 빅데이터, 분산네트워크, 데이터베이스', NULL),
(2, '강승택', '전자파 해석, 초고주파 전자회로, 안테나, 마이크로파 공학', NULL),
(3, '이은규', '컴퓨터 보안, 사물인터넷, 에너지 IT, 차량 네트워킹', NULL),
(4, '조경훈', '지능시스템, 로보틱스, 최적제어, 제어시스템 머신러닝', NULL),
(5, '김영필', '운영체제, 분산 시스템, 클라우드 컴퓨팅', NULL),
(6, '김도엽', '통신 네트워크 최적화, 머신러닝, 알고리즘 설계', NULL),
(7, '안승환', '인공지능, 생성모형, 분포학습', NULL),
(8, '김경원', '무선통신, 무선채널, 무선네트워크', NULL)
ON CONFLICT DO NOTHING;

-- 위에서 id를 직접 넣었으므로 IDENTITY 시퀀스를 최댓값으로 맞춘다.
-- PostgreSQL은 id를 직접 넣으면 시퀀스가 따라 올라가지 않아서, 안 맞추면 앱이 처음 저장할 때 id 1부터 다시 써서 PK가 충돌한다.
SELECT setval(pg_get_serial_sequence('professor', 'professor_id'), (SELECT MAX(professor_id) FROM professor));
