-- 선점했으나 처리하지 못한 항목을 대기열 앞으로 되돌린다.
-- 종료 절차와 처리 실패 양쪽에서 쓰인다.
-- KEYS[1] 대기열  KEYS[2] 점유 기한  KEYS[3] 소유자
-- ARGV[1] 소유자 ID, 이후 항목 ID의 반복
local released = 0
for i = 2, #ARGV do
  local taskId = ARGV[i]
  if redis.call('HGET', KEYS[3], taskId) == ARGV[1] then
    redis.call('ZREM', KEYS[2], taskId)
    redis.call('HDEL', KEYS[3], taskId)
    redis.call('LPUSH', KEYS[1], taskId)
    released = released + 1
  end
end
return released
