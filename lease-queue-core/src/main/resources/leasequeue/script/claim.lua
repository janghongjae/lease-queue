-- 대기 → 처리중 전이를 한 번의 원자 연산으로 묶는다.
-- 여러 인스턴스가 동시에 호출해도 같은 항목이 두 곳에 배정되지 않는다.
-- KEYS[1] 대기열  KEYS[2] 점유 기한  KEYS[3] 소유자  KEYS[4] 페이로드  KEYS[5] 항목-배치 매핑
-- ARGV[1] 소유자 ID  ARGV[2] 최대 선점 건수  ARGV[3] 점유 기한(epoch ms)
local limit = tonumber(ARGV[2])
local claimed = {}
for i = 1, limit do
  local taskId = redis.call('LPOP', KEYS[1])
  if not taskId then
    break
  end
  redis.call('ZADD', KEYS[2], ARGV[3], taskId)
  redis.call('HSET', KEYS[3], taskId, ARGV[1])
  table.insert(claimed, taskId)
  table.insert(claimed, redis.call('HGET', KEYS[5], taskId) or '')
  table.insert(claimed, redis.call('HGET', KEYS[4], taskId) or '')
end
return claimed
