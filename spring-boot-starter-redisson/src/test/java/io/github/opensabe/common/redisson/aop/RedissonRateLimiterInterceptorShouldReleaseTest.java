package io.github.opensabe.common.redisson.aop;

import java.lang.annotation.Annotation;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.redisson.api.RateIntervalUnit;
import org.redisson.api.RateType;

import io.github.opensabe.common.redisson.annotation.RedissonRateLimiter;

class RedissonRateLimiterInterceptorShouldReleaseTest {

    @Test
    void defaultEmptyRollbackForNeverReleases() {
        RedissonRateLimiter ann = annotation(new Class[0], new Class[0]);
        Assertions.assertFalse(RedissonRateLimiterInterceptor.shouldRelease(ann, new IllegalStateException()));
        Assertions.assertFalse(RedissonRateLimiterInterceptor.shouldRelease(ann, new Exception()));
    }

    @Test
    void rollbackForMatchingExceptionReleases() {
        RedissonRateLimiter ann = annotation(new Class[]{IllegalStateException.class}, new Class[0]);
        Assertions.assertTrue(RedissonRateLimiterInterceptor.shouldRelease(ann, new IllegalStateException()));
        Assertions.assertFalse(RedissonRateLimiterInterceptor.shouldRelease(ann, new IllegalArgumentException()));
    }

    @Test
    void rollbackForParentTypeMatchesSubclass() {
        RedissonRateLimiter ann = annotation(new Class[]{RuntimeException.class}, new Class[0]);
        Assertions.assertTrue(RedissonRateLimiterInterceptor.shouldRelease(ann, new IllegalStateException()));
    }

    @Test
    void noRollbackForTakesPrecedence() {
        RedissonRateLimiter ann = annotation(
                new Class[]{RuntimeException.class},
                new Class[]{IllegalArgumentException.class}
        );
        Assertions.assertFalse(RedissonRateLimiterInterceptor.shouldRelease(ann, new IllegalArgumentException()));
        Assertions.assertTrue(RedissonRateLimiterInterceptor.shouldRelease(ann, new IllegalStateException()));
    }

    @SuppressWarnings("unchecked")
    private static RedissonRateLimiter annotation(
            Class<? extends Throwable>[] rollbackFor,
            Class<? extends Throwable>[] noRollbackFor
    ) {
        return new RedissonRateLimiter() {
            @Override
            public Class<? extends Annotation> annotationType() {
                return RedissonRateLimiter.class;
            }

            @Override
            public String name() {
                return "test";
            }

            @Override
            public long permits() {
                return 1;
            }

            @Override
            public Type type() {
                return Type.TRY;
            }

            @Override
            public RateType rateType() {
                return RateType.OVERALL;
            }

            @Override
            public long rateInterval() {
                return 1;
            }

            @Override
            public long rate() {
                return 1;
            }

            @Override
            public RateIntervalUnit rateIntervalUnit() {
                return RateIntervalUnit.SECONDS;
            }

            @Override
            public long keepAlive() {
                return 0;
            }

            @Override
            public TimeUnit keepAliveTimeUnit() {
                return TimeUnit.MILLISECONDS;
            }

            @Override
            public long waitTime() {
                return -1;
            }

            @Override
            public TimeUnit timeUnit() {
                return TimeUnit.MILLISECONDS;
            }

            @Override
            public Class<? extends Throwable>[] rollbackFor() {
                return rollbackFor;
            }

            @Override
            public Class<? extends Throwable>[] noRollbackFor() {
                return noRollbackFor;
            }
        };
    }
}
