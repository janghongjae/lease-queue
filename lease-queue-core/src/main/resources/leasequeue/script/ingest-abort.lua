-- 적재 실패 시 선점을 즉시 해제해 재시도를 막지 않는다.
-- KEYS[1] 적재 선점 키
-- ARGV[1] 선점 토큰
if redis.call('GET', KEYS[1]) == ARGV[1] then
  return redis.call('DEL', KEYS[1])
end
return 0
