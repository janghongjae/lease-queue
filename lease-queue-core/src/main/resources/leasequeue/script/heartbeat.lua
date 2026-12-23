-- 처리에 시간이 걸리는 항목의 점유 기한을 연장한다.
-- 소유자가 일치하는 항목만 연장하므로, 이미 회수된 항목은 되살아나지 않는다.
-- KEYS[1] 점유 기한  KEYS[2] 소유자
-- ARGV[1] 소유자 ID  ARGV[2] 새 기한(epoch ms), 이후 항목 ID의 반복
local renewed = 0
for i = 3, #ARGV do
  local taskId = ARGV[i]
  if redis.call('HGET', KEYS[2], taskId) == ARGV[1] then
    redis.call('ZADD', KEYS[1], 'XX', ARGV[2], taskId)
    renewed = renewed + 1
  end
end
return renewed
