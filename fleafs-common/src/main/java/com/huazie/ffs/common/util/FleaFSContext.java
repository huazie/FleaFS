package com.huazie.ffs.common.util;

/**
 * FleaFS 请求上下文
 *
 * <p> 保存当前调用方的账户身份，供业务层做文件归属校验与归属过滤。身份只能取自框架的
 * {@code RequestPublicData}（Web 层过滤器可见），SV 层入参报文不承载调用方身份，故以线程上下文传递。
 *
 * <p> 框架的过滤器链为单向前置链（{@code InvokeServiceFilter} 之前执行完毕），没有响应后置钩子，
 * 因此上下文在线程归还容器后仍可能保留本次身份。写入方 {@code FleaFSAuthCheckFilter} 对每个
 * FleaFS 请求都会重新覆盖，读取方仅在本请求链路内取值；若将来本 war 内出现不经过该过滤器的入口，
 * 需在该入口显式调用 {@link #clear()}。
 *
 * @author huazie
 * @version 1.0.0
 * @since 1.0.0
 */
public class FleaFSContext {

    private static final ThreadLocal<Identity> IDENTITY = new ThreadLocal<>();

    private FleaFSContext() {
    }

    /**
     * 绑定当前请求的调用方身份
     *
     * @param systemAccountId 系统账户编号
     * @param accountId 操作账户编号
     * @since 1.0.0
     */
    public static void setIdentity(Long systemAccountId, Long accountId) {
        IDENTITY.set(new Identity(systemAccountId, accountId));
    }

    /**
     * 获取当前请求的系统账户编号
     *
     * @return 系统账户编号，未绑定身份时返回null
     * @since 1.0.0
     */
    public static Long getSystemAccountId() {
        Identity identity = IDENTITY.get();
        return identity == null ? null : identity.systemAccountId;
    }

    /**
     * 获取当前请求的操作账户编号
     *
     * @return 操作账户编号，未绑定身份时返回null
     * @since 1.0.0
     */
    public static Long getAccountId() {
        Identity identity = IDENTITY.get();
        return identity == null ? null : identity.accountId;
    }

    /**
     * 清除当前线程绑定的调用方身份
     *
     * @since 1.0.0
     */
    public static void clear() {
        IDENTITY.remove();
    }

    /**
     * 调用方身份
     *
     * @since 1.0.0
     */
    private static final class Identity {

        private final Long systemAccountId;

        private final Long accountId;

        private Identity(Long systemAccountId, Long accountId) {
            this.systemAccountId = systemAccountId;
            this.accountId = accountId;
        }
    }
}
