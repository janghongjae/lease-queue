-- 배치에 속한 항목을 대기열에 넣는다.
-- 멤버 집합에 새로 들어간 항목만 적재해, 같은 항목이 두 번 들어와도 큐가 부풀지 않는다.
-- KEYS[1] 대기열  KEYS[2] 페이로드  KEYS[3] 항목-배치 매핑  KEYS[4] 배치 멤버 집합
-- ARGV[1] 배치 ID, 이후 (항목 ID, 페이로드) 쌍의 반복
local batchId = ARGV[1]
local added = 0
for i = 2, #ARGV, 2 do
  local taskId = ARGV[i]
  if redis.call('SADD', KEYS[4], taskId) == 1 then
    redis.call('HSET', KEYS[2], taskId, ARGV[i + 1])
    redis.call('HSET', KEYS[3], taskId, batchId)
    redis.call('RPUSH', KEYS[1], taskId)
    added = added + 1
  end
end
return added
