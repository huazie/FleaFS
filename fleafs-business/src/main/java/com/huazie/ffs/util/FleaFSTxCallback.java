package com.huazie.ffs.util;

import com.huazie.fleaframework.common.slf4j.FleaLogger;
import com.huazie.fleaframework.common.slf4j.impl.FleaLoggerProxy;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationAdapter;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * FleaFS事务回调工具类
 *
 * <p> 用于把 FastDFS、ElasticSearch 等外部 IO 推迟到本地事务出结果之后再执行：
 * 提交后执行的动作不会因外部写入失败而留下库中无据的索引；回滚后执行的动作用于清理
 * 事务开始前已产生、且随回滚变成无主数据的外部对象。
 *
 * <p> 回调异常只记录日志不向外抛出：事务已完成，抛异常既不能撤销提交，也会让调用方误判业务失败。
 *
 * @author huazie
 * @version 1.0.0
 * @since 1.0.0
 */
public class FleaFSTxCallback {

    private static final FleaLogger LOGGER = FleaLoggerProxy.getProxyInstance(FleaFSTxCallback.class);

    private FleaFSTxCallback() {
    }

    /**
     * 注册事务提交后执行的动作，无事务时立即执行
     *
     * @param desc   动作描述，仅用于日志
     * @param action 待执行动作
     * @since 1.0.0
     */
    public static void afterCommit(String desc, Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            run(desc, action);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronizationAdapter() {
            @Override
            public void afterCommit() {
                run(desc, action);
            }
        });
    }

    /**
     * 注册事务回滚后执行的补偿动作，无事务时不注册（不存在回滚）
     *
     * @param desc   动作描述，仅用于日志
     * @param action 待执行动作
     * @since 1.0.0
     */
    public static void afterRollback(String desc, Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronizationAdapter() {
            @Override
            public void afterCompletion(int status) {
                if (TransactionSynchronization.STATUS_COMMITTED != status) {
                    run(desc, action);
                }
            }
        });
    }

    /**
     * 执行动作并兜住异常
     *
     * @param desc   动作描述
     * @param action 待执行动作
     * @since 1.0.0
     */
    private static void run(String desc, Runnable action) {
        try {
            action.run();
        } catch (Exception e) {
            LOGGER.error("事务回调执行失败: {}", desc, e);
        }
    }
}
