/*
 * Copyright 2025 opensabe-tech
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.github.opensabe.common.redisson.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.concurrent.TimeUnit;

import org.redisson.api.RateType;

@Documented
@Inherited
@Retention(RetentionPolicy.RUNTIME)
@Target(
        {ElementType.METHOD, ElementType.TYPE}
)
public @interface RedissonRateLimiter {
    String DEFAULT_PREFIX = "redisson:rateLimiter:";

    /**
     * 可以通过 RedissonRateLimiterName 指定限流器名称
     * 对于不通过参数指定名称的，可以使用这个方法指定
     * 如果 RedissonRateLimiterName 为空，这个 name 也是默认的 空字符串，则限流器不生效
     */
    String name() default "";


    String prefix() default DEFAULT_PREFIX;

    /**
     * 每次限流器获取的量
     */
    long permits() default 1;

    /**
     * 被限流之后的表现
     * 默认是阻塞等待
     */
    Type type() default Type.BLOCK;

    /**
     * @see RateType
     */
    RateType rateType();

    /**
     * 时间区间
     */
    long rateInterval();

    /**
     * 在 rateInterval 内，最多有多少个 permits
     */
    long rate();

    /**
     * 时间区间单位
     */
    TimeUnit rateIntervalUnit();

    /**
     * 令牌存活时间,keepAliveTimeUnit()
     */
    long keepAlive() default 0L;

    /**
     * 时间单位
     */
    TimeUnit keepAliveTimeUnit() default TimeUnit.MILLISECONDS;

    /**
     * 仅对 Type.TRY 生效，等待时间
     * 如果为负数则不等待
     */
    long waitTime() default -1L;

    /**
     * 时间单位
     */
    TimeUnit timeUnit() default TimeUnit.MILLISECONDS;

    /**
     * 业务方法抛出匹配异常时，返还本次已获取的 permits（调用 {@code RRateLimiter.release}）。
     * <p>
     * 默认为空数组：不返还，与历史行为一致。只有显式指定了类型，且抛出异常是其子类时才会 release。
     * {@link #noRollbackFor()} 优先级更高。
     */
    Class<? extends Throwable>[] rollbackFor() default {};

    /**
     * 即使命中 {@link #rollbackFor()}，这些异常也不返还 permits。
     */
    Class<? extends Throwable>[] noRollbackFor() default {};

    enum Type {
        /**
         * 获取不到就阻塞等待
         */
        BLOCK,
        /**
         * 获取不到就抛异常
         */
        TRY
    }
}
