-- 항목 완료를 기록하고 배치 마감 여부를 판정한다.
-- 잔여량은 따로 세지 않고 멤버 집합의 크기에서 파생한다.
-- 멤버 제거가 멱등이므로 같은 항목이 두 번 완료돼도 잔여 수가 어긋나지 않는다.
-- KEYS[1] 대기열  KEYS[2] 점유 기한  KEYS[3] 소유자  KEYS[4] 페이로드
-- KEYS[5] 항목-배치 매핑  KEYS[6] 배치 멤버 집합  KEYS[7] 배치 마감 선점 키
-- ARGV[1] 소유자 ID  ARGV[2] 항목 ID  ARGV[3] 마감 선점 유효기간(ms)
local taskId = ARGV[2]
local holder = redis.call('HGET', KEYS[3], taskId)
if holder and holder ~= ARGV[1] then
  -- 점유가 만료돼 다른 소유자에게 넘어간 뒤의 뒤늦은 완료 보고는 반영하지 않는다.
  return { 0, -1, 0 }
end
if not holder then
  -- 회수돼 대기열로 돌아가 있을 수 있으므로 유령 항목을 함께 걷어낸다.
  redis.call('LREM', KEYS[1], 0, taskId)
end
redis.call('ZREM', KEYS[2], taskId)
redis.call('HDEL', KEYS[3], taskId)
redis.call('HDEL', KEYS[4], taskId)
redis.call('HDEL', KEYS[5], taskId)
redis.call('SREM', KEYS[6], taskId)

local remaining = redis.call('SCARD', KEYS[6])
local sealed = 0
if remaining == 0 then
  -- 마감 후처리는 선점에 성공한 단 하나의 호출자만 수행한다.
  if redis.call('SET', KEYS[7], ARGV[1], 'NX', 'PX', ARGV[3]) then
    sealed = 1
  end
end
return { 1, remaining, sealed }
