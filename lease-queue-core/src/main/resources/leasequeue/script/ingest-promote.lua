-- 적재 선점 2단계: 적재가 끝난 뒤에만 긴 유효기간으로 승격한다.
-- 승격된 뒤부터는 같은 요청이 다시 들어와도 중복 적재되지 않는다.
-- KEYS[1] 적재 선점 키
-- ARGV[1] 선점 토큰  ARGV[2] 2단계 유효기간(ms)
if redis.call('GET', KEYS[1]) == ARGV[1] then
  redis.call('PEXPIRE', KEYS[1], ARGV[2])
  return 1
end
return 0
