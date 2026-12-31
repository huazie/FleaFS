package com.huazie.ffs.base.service;

import com.huazie.ffs.base.dao.impl.FleaTokenInfoDAOImpl;
import com.huazie.ffs.base.dao.interfaces.IFleaTokenInfoDAO;
import com.huazie.ffs.base.entity.FleaTokenInfo;
import com.huazie.ffs.base.service.impl.FleaTokenInfoSVImpl;
import com.huazie.ffs.base.util.FleaFSCheck;
import com.huazie.ffs.common.OperateTypeEnum;
import com.huazie.fleaframework.common.EntityStateEnum;
import com.huazie.fleaframework.common.exceptions.CommonException;
import com.huazie.fleaframework.db.common.exceptions.ServiceException;
import org.junit.Test;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * 鉴权令牌消费的离线单元测试：不启动 Spring 上下文、不连接数据库，
 * 用动态代理假 DAO 验证操作类型绑定与消费后作废的编排行为。
 *
 * @author huazie
 * @version 1.0.0
 * @since 1.0.0
 */
public class FleaTokenConsumeTest {

    private static final String TOKEN_ID = "TOKEN-UPLOAD-0001";

    private static Date shiftMinutes(int minutes) {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.MINUTE, minutes);
        return cal.getTime();
    }

    private static FleaTokenInfo newToken(String operationType) {
        FleaTokenInfo info = new FleaTokenInfo(TOKEN_ID);
        info.setOperationType(operationType);
        info.setState(EntityStateEnum.IN_USE.getState());
        info.setEffectiveDate(shiftMinutes(-5));
        info.setExpiryDate(shiftMinutes(5));
        return info;
    }

    /** 模拟 DAO：记录调用顺序，lock 返回预设结果，update 原样返回入参 */
    private static IFleaTokenInfoDAO fakeDao(final FleaTokenInfo[] lockResult, final List<String> calls) {
        return (IFleaTokenInfoDAO) Proxy.newProxyInstance(
                IFleaTokenInfoDAO.class.getClassLoader(),
                new Class<?>[]{IFleaTokenInfoDAO.class},
                new InvocationHandler() {
                    @Override
                    public Object invoke(Object proxy, Method method, Object[] args) {
                        String name = method.getName();
                        if ("lockValidFleaTokenInfo".equals(name)) {
                            calls.add("lock:" + args[0]);
                            return lockResult[0];
                        }
                        if ("update".equals(name)) {
                            calls.add("update");
                            return args[0];
                        }
                        if ("toString".equals(name)) {
                            return "FakeTokenInfoDAO";
                        }
                        if ("hashCode".equals(name)) {
                            return System.identityHashCode(proxy);
                        }
                        if ("equals".equals(name)) {
                            return proxy == args[0];
                        }
                        return null;
                    }
                });
    }

    private static FleaTokenInfoSVImpl svWithFakeDao(final FleaTokenInfo[] lockResult, final List<String> calls) {
        FleaTokenInfoSVImpl sv = new FleaTokenInfoSVImpl();
        sv.setFleaTokenInfoDao(fakeDao(lockResult, calls));
        return sv;
    }

    @Test
    public void checkTokenAcceptsMatchingOperateType() {
        FleaTokenInfo token = newToken(OperateTypeEnum.UPLOAD.getType());
        FleaFSCheck.checkFleaTokenInfo(token, TOKEN_ID, OperateTypeEnum.UPLOAD);
    }

    @Test
    public void checkTokenRejectsMismatchedOperateType() {
        FleaTokenInfo token = newToken(OperateTypeEnum.UPLOAD.getType());
        try {
            FleaFSCheck.checkFleaTokenInfo(token, TOKEN_ID, OperateTypeEnum.DELETE);
            fail("UPLOAD 令牌不应通过删除操作校验");
        } catch (ServiceException e) {
            assertEquals("ERROR-SERVICE0000000018", e.getKey());
            assertTrue(e.getMessage().contains(OperateTypeEnum.DELETE.getName()));
            assertFalse(e.getMessage().contains(TOKEN_ID));
        }
    }

    @Test
    public void checkTokenRejectsMissingToken() {
        try {
            FleaFSCheck.checkFleaTokenInfo(null, TOKEN_ID, OperateTypeEnum.UPLOAD);
            fail("缺失的鉴权信息不应通过校验");
        } catch (ServiceException e) {
            assertEquals("ERROR-SERVICE0000000004", e.getKey());
        }
    }

    @Test
    public void consumeLocksThenInvalidatesToken() throws CommonException {
        FleaTokenInfo token = newToken(OperateTypeEnum.UPLOAD.getType());
        Date originalExpiry = token.getExpiryDate();
        List<String> calls = new ArrayList<String>();
        FleaTokenInfoSVImpl sv = svWithFakeDao(new FleaTokenInfo[]{token}, calls);

        long before = System.currentTimeMillis();
        FleaTokenInfo consumed = sv.consumeValidFleaTokenInfo(TOKEN_ID, OperateTypeEnum.UPLOAD);
        long after = System.currentTimeMillis();

        assertSame(token, consumed);
        assertEquals(Arrays.asList("lock:" + TOKEN_ID, "update"), calls);
        assertEquals(EntityStateEnum.BE_DELETED.getState(), token.getState().intValue());
        assertFalse(originalExpiry.equals(token.getExpiryDate()));
        long expiry = token.getExpiryDate().getTime();
        assertTrue(expiry >= before - 1000L && expiry <= after + 1000L);
    }

    @Test
    public void consumeMismatchedOperateTypeDoesNotInvalidateToken() throws CommonException {
        FleaTokenInfo token = newToken(OperateTypeEnum.UPLOAD.getType());
        Date originalExpiry = token.getExpiryDate();
        List<String> calls = new ArrayList<String>();
        FleaTokenInfoSVImpl sv = svWithFakeDao(new FleaTokenInfo[]{token}, calls);

        try {
            sv.consumeValidFleaTokenInfo(TOKEN_ID, OperateTypeEnum.DELETE);
            fail("操作类型不匹配时不应允许消费");
        } catch (ServiceException e) {
            assertEquals("ERROR-SERVICE0000000018", e.getKey());
            assertFalse(e.getMessage().contains(TOKEN_ID));
        }

        assertEquals(Collections.singletonList("lock:" + TOKEN_ID), calls);
        assertEquals(EntityStateEnum.IN_USE.getState(), token.getState().intValue());
        assertEquals(originalExpiry, token.getExpiryDate());
    }

    @Test
    public void consumeInvalidTokenRejectedWithoutUpdate() throws CommonException {
        List<String> calls = new ArrayList<String>();
        FleaTokenInfoSVImpl sv = svWithFakeDao(new FleaTokenInfo[]{null}, calls);

        try {
            sv.consumeValidFleaTokenInfo(TOKEN_ID, OperateTypeEnum.UPLOAD);
            fail("不可用令牌不应允许消费");
        } catch (ServiceException e) {
            assertEquals("ERROR-SERVICE0000000004", e.getKey());
        }

        assertEquals(Collections.singletonList("lock:" + TOKEN_ID), calls);
    }

    @Test
    public void daoValidityMatchesTokenStateAndWindow() throws Exception {
        FleaTokenInfoDAOImpl dao = new FleaTokenInfoDAOImpl();
        Method isValid = FleaTokenInfoDAOImpl.class.getDeclaredMethod("isValid", FleaTokenInfo.class);
        isValid.setAccessible(true);

        assertTrue((Boolean) isValid.invoke(dao, newToken(OperateTypeEnum.UPLOAD.getType())));

        FleaTokenInfo deleted = newToken(OperateTypeEnum.UPLOAD.getType());
        deleted.setState(EntityStateEnum.BE_DELETED.getState());
        assertFalse((Boolean) isValid.invoke(dao, deleted));

        FleaTokenInfo expired = newToken(OperateTypeEnum.UPLOAD.getType());
        expired.setExpiryDate(shiftMinutes(-1));
        assertFalse((Boolean) isValid.invoke(dao, expired));

        FleaTokenInfo notEffective = newToken(OperateTypeEnum.UPLOAD.getType());
        notEffective.setEffectiveDate(shiftMinutes(1));
        assertFalse((Boolean) isValid.invoke(dao, notEffective));

        assertFalse((Boolean) isValid.invoke(dao, new Object[]{null}));
    }
}
