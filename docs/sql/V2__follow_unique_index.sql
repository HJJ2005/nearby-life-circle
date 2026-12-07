-- Run the duplicate check first. Resolve any duplicate rows manually before applying the index.
SELECT user_id, follow_user_id, COUNT(*) AS duplicate_count
FROM tb_follow
GROUP BY user_id, follow_user_id
HAVING COUNT(*) > 1;

-- Enforces one relationship per follower/followed-user pair.
ALTER TABLE tb_follow
    ADD UNIQUE INDEX uk_follow_user_pair (user_id, follow_user_id);
