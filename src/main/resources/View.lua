
local articleId = ARGV[1]

local articleKey = "article:" .. articleId


local views = redis.call("HINCRBY", articleKey, "view_count", 1)


local message = redis.call("HGETALL", articleKey)


return {views, message}