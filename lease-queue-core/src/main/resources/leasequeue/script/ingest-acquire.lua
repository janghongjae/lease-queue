-- 적재 선점 1단계: 짧은 만료로 자리만 잡는다.
-- 적재 도중 프로세스가 죽어도 만료가 짧아 영구 잠김이 생기지 않는다.
-- KEYS[1] 적재 선점 키
-- ARGV[1] 선점 토큰  ARGV[2] 1단계 만료(ms)
if redis.call('SET', KEYS[1], ARGV[1], 'NX', 'PX', ARGV[2]) then
  return 1
end
return 0
