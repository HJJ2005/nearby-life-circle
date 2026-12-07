package com.hjj.utils;

public final class RedisConstants {
    private RedisConstants() {
    }

    public static final String LOGIN_CODE_KEY = "login:code:";
    public static final Long LOGIN_CODE_TTL = 2L;
    public static final String LOGIN_USER_TOKEN = "login:token:";
    public static final Long LOGIN_USER_TTL = 36000L;

    public static final Long CACHE_NULL_TTL = 2L;
    public static final Long CACHE_PLACE_TTL = 30L;
    public static final String CACHE_PLACE_KEY = "cache:place:";
    public static final String LOCK_PLACE_KEY = "lock:place:";
    public static final Long LOCK_PLACE_TTL = 10L;

    public static final String FEED_KEY = "feed:";
    public static final String SHOP_GEO_KEY = "place:geo:";
    public static final String USER_SIGN_KEY = "sign:";
    public static final String UV_POST_KEY = "uv:post:";
    public static final Long UV_POST_TTL = 2L;
}
