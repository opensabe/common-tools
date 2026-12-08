package io.github.opensabe.common.redisson.aop;

import io.github.opensabe.common.redisson.annotation.RedissonRateLimiter;
import io.github.opensabe.common.redisson.annotation.RedissonRateLimiterName;
import io.github.opensabe.common.redisson.exceptions.RedissonClientException;
import io.github.opensabe.common.observation.UnifiedObservationFactory;
import io.github.opensabe.common.redisson.exceptions.RedissonRateLimiterException;
import io.github.opensabe.common.utils.json.JsonUtil;
import lombok.extern.log4j.Log4j2;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.apache.commons.lang3.StringUtils;
import org.redisson.api.RRateLimiter;
import org.redisson.api.RateLimiterConfig;
import org.redisson.api.RedissonClient;
import org.springframework.expression.ParserContext;
import org.springframework.expression.common.TemplateParserContext;
import org.springframework.expression.spel.standard.SpelExpressionParser;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.lang.reflect.Method;
import java.time.Duration;

/**
 * redisson 限流器核心实现类
 */
@Log4j2
public class RedissonRateLimiterInterceptor implements MethodInterceptor {

    private final RedissonClient redissonClient;
    private final RedissonRateLimiterCachedPointcut redissonRateLimiterCachedPointcut;
    private final UnifiedObservationFactory unifiedObservationFactory;
    private final SpelExpressionParser parser = new SpelExpressionParser();
    private final ParserContext context = new TemplateParserContext();

    public RedissonRateLimiterInterceptor(RedissonClient redissonClient, RedissonRateLimiterCachedPointcut redissonRateLimiterCachedPointcut, UnifiedObservationFactory unifiedObservationFactory) {
        this.redissonClient = redissonClient;
        this.redissonRateLimiterCachedPointcut = redissonRateLimiterCachedPointcut;
        this.unifiedObservationFactory = unifiedObservationFactory;
    }

    @Nullable
    @Override
    public Object invoke(@Nonnull MethodInvocation invocation) throws Throwable {
        Method method = invocation.getMethod();
        Class<?> clazz = invocation.getThis().getClass();
        RedissonRateLimiterProperties rateLimiterProperties = redissonRateLimiterCachedPointcut.getRedissonProperties(method, clazz);
        if (rateLimiterProperties == null || rateLimiterProperties == AbstractRedissonProperties.NONE) {
            log.error("RedissonRateLimiterInterceptor-invoke error! Cannot find corresponding RedissonRateLimiterProperties, method {} run without rateLimit", method.getName());
            return invocation.proceed();
        }
        RedissonRateLimiter redissonRateLimiter = rateLimiterProperties.getRedissonRateLimiter();
        String rateLimiterName = getRateLimiterName(rateLimiterProperties, invocation.getArguments());
        rateLimiterProperties.setRateLimiterName(rateLimiterName);
        RRateLimiter rateLimiter = redissonClient.getRateLimiter(rateLimiterName);
        long keepAliveTime= redissonRateLimiter.keepAlive();
        if(keepAliveTime>0){
            Duration kat=Duration.ofMillis(redissonRateLimiter.keepAliveTimeUnit().toMillis(redissonRateLimiter.rateInterval()));
            rateLimiter.trySetRate(redissonRateLimiter.rateType(),
                    redissonRateLimiter.rate(),
                    Duration.ofMillis(redissonRateLimiter.rateIntervalUnit().toMillis(redissonRateLimiter.rateInterval())),
                    kat
            );
        } else {
            rateLimiter.trySetRate(redissonRateLimiter.rateType(),
                    redissonRateLimiter.rate(),
                    Duration.ofMillis(redissonRateLimiter.rateIntervalUnit().toMillis(redissonRateLimiter.rateInterval()))
            );
        }
        RateLimiterConfig config = rateLimiter.getConfig();
        if (
                !config.getRate().equals(redissonRateLimiter.rate())
                        || !config.getRateInterval().equals(redissonRateLimiter.rateIntervalUnit().toMillis(redissonRateLimiter.rateInterval()))
                        || !config.getRateType().equals(redissonRateLimiter.rateType())
        ) {
            log.warn(
                    "RedissonRateLimiterInterceptor-invoke RRateLimiter config {} does not equal to current config {}, reset it. If this happens all the time, please check if you set various configuration for RRateLimiter of same name",
                    JsonUtil.toJSONString(redissonRateLimiter), JsonUtil.toJSONString(config)
            );
            rateLimiter.setRate(
                    redissonRateLimiter.rateType(),
                    redissonRateLimiter.rate(),
                    redissonRateLimiter.rateInterval(),
                    redissonRateLimiter.rateIntervalUnit()
            );
            config = rateLimiter.getConfig();
        }
        boolean acquired = false;
        if (redissonRateLimiter.type() == RedissonRateLimiter.Type.BLOCK) {
            rateLimiter.acquire(redissonRateLimiter.permits());
            acquired = true;
        } else if (redissonRateLimiter.type() == RedissonRateLimiter.Type.TRY) {
            if (redissonRateLimiter.waitTime() < 0) {
                if (!rateLimiter.tryAcquire(redissonRateLimiter.permits())) {
                    throw new RedissonRateLimiterException("Cannot acquire permits of RRateLimiter with name: " + rateLimiterName + ", rate: " + JsonUtil.toJSONString(config));
                }
            } else {
                if (!rateLimiter.tryAcquire(redissonRateLimiter.permits(), redissonRateLimiter.waitTime(), redissonRateLimiter.timeUnit())) {
                    throw new RedissonRateLimiterException("Cannot acquire permits of RRateLimiter with name: " + rateLimiterName + ", rate: " + JsonUtil.toJSONString(config));
                }
            }
            acquired = true;
        }
        try {
            return invocation.proceed();
        } catch (Throwable t) {
            if (acquired && shouldRelease(redissonRateLimiter, t)) {
                releaseQuietly(rateLimiter, redissonRateLimiter.permits(), rateLimiterName, method);
            }
            throw t;
        }
    }

    /**
     * 默认不 release；仅当 {@code rollbackFor} 非空且异常命中，且未命中 {@code noRollbackFor} 时返还。
     */
    static boolean shouldRelease(RedissonRateLimiter redissonRateLimiter, Throwable thrown) {
        Class<? extends Throwable>[] noRollbackFor = redissonRateLimiter.noRollbackFor();
        for (Class<? extends Throwable> excluded : noRollbackFor) {
            if (excluded.isAssignableFrom(thrown.getClass())) {
                return false;
            }
        }
        Class<? extends Throwable>[] rollbackFor = redissonRateLimiter.rollbackFor();
        if (rollbackFor.length == 0) {
            return false;
        }
        for (Class<? extends Throwable> included : rollbackFor) {
            if (included.isAssignableFrom(thrown.getClass())) {
                return true;
            }
        }
        return false;
    }

    private void releaseQuietly(RRateLimiter rateLimiter, long permits, String rateLimiterName, Method method) {
        try {
            rateLimiter.release(permits);
            log.debug("RedissonRateLimiterInterceptor-invoke released {} permits of {}, method: {}", permits, rateLimiterName, method.getName());
        } catch (Throwable e) {
            log.error("RedissonRateLimiterInterceptor-invoke failed to release {} permits of {}, method: {}", permits, rateLimiterName, method.getName(), e);
        }
    }

    private String getRateLimiterName(RedissonRateLimiterProperties rateLimiterProperties, Object... params) {
        StringBuilder lockName = new StringBuilder();
        RedissonRateLimiterName redissonRateLimiterName = rateLimiterProperties.getRedissonRateLimiterName();
        if (redissonRateLimiterName != null) {
            int parameterIndex = rateLimiterProperties.getParameterIndex();
            String prefix = redissonRateLimiterName.prefix();
            String expression = redissonRateLimiterName.expression();
            if (StringUtils.isNotBlank(expression)) {
                lockName.append(prefix).append(parser.parseExpression(expression, context).getValue(params[parameterIndex]));
            } else {
                lockName.append(prefix).append(params[parameterIndex]);
            }
        } else {
            lockName.append(rateLimiterProperties.getRedissonRateLimiter().name());
        }
        return lockName.toString();
    }
}
