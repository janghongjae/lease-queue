-- 기한이 지난 점유를 거둬 대기열로 되돌린다.
-- 인스턴스가 비정상 종료해도 항목이 영구히 묶이지 않는 근거가 된다.
-- KEYS[1] 대기열  KEYS[2] 점유 기한  KEYS[3] 소유자
-- ARGV[1] 현재 시각(epoch ms)  ARGV[2] 한 번에 회수할 최대 건수
local expired = redis.call('ZRANGEBYSCORE', KEYS[2], '-inf', ARGV[1], 'LIMIT', 0, ARGV[2])
for i = 1, #expired do
  local taskId = expired[i]
  redis.call('ZREM', KEYS[2], taskId)
  redis.call('HDEL', KEYS[3], taskId)
  redis.call('LPUSH', KEYS[1], taskId)
end
return expired
