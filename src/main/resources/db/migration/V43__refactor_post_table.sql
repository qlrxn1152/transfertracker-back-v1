-- 1. 새로운 컬럼 추가
ALTER TABLE post
    ADD COLUMN external_post_created_at DATETIME(6) NULL,
    ADD COLUMN classification_status
        ENUM('PENDING', 'COMPLETED', 'FAILED') NULL;


-- 2. 기존 게시물 데이터 초기화
UPDATE post
SET external_post_created_at = content_created_at,
    classification_status = 'COMPLETED';


-- 3. NOT NULL 제약조건 적용 및 content 타입 변경
ALTER TABLE post
    MODIFY COLUMN external_post_created_at DATETIME(6) NOT NULL,
    MODIFY COLUMN classification_status
    ENUM('PENDING', 'COMPLETED', 'FAILED') NOT NULL,
    MODIFY COLUMN content TEXT NOT NULL;


-- 4. 기존 외래키 제약조건 제거
ALTER TABLE post
DROP FOREIGN KEY fk_post_transfer_player,
    DROP FOREIGN KEY fk_post_transfer_from,
    DROP FOREIGN KEY fk_post_transfer_to;


-- 5. 불필요한 컬럼 제거
ALTER TABLE post
DROP COLUMN news_type,
    DROP COLUMN context_analysis_status,
    DROP COLUMN transfer_player_id,
    DROP COLUMN transfer_from_team_id,
    DROP COLUMN transfer_to_team_id,
    DROP COLUMN transfer_stage,
    DROP COLUMN transfer_player_name,
    DROP COLUMN transfer_from_team_name,
    DROP COLUMN transfer_to_team_name;


-- 6. 분류 상태 인덱스 생성
CREATE INDEX idx_post_classification_status
    ON post (classification_status);