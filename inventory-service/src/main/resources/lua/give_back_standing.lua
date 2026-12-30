-- KEYS[1]: key chứa số vé còn lại, ARGV[1]: số vé trả lại
-- Trả về: 1 = đã cộng, -1 = chưa nạp tồn kho nên không làm gì
if redis.call('EXISTS', KEYS[1]) == 0 then
    return -1
end
redis.call('INCRBY', KEYS[1], ARGV[1])
return 1