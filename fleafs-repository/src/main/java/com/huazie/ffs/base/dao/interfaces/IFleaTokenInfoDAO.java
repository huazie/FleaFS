package com.huazie.ffs.base.dao.interfaces;

import com.huazie.ffs.base.entity.FleaTokenInfo;
import com.huazie.fleaframework.common.exceptions.CommonException;
import com.huazie.fleaframework.db.jpa.dao.interfaces.IAbstractFleaJPADAO;

/**
 * Flea鉴权信息DAO层接口
 *
 * @author huazie
 * @version 1.0.0
 * @since 1.0.0
 */
public interface IFleaTokenInfoDAO extends IAbstractFleaJPADAO<FleaTokenInfo> {

    /**
     * 查询有效的Flea鉴权信息
     *
     * @param token 鉴权token
     * @return Flea鉴权信息
     * @throws CommonException 通用异常
     * @since 1.0.0
     */
    FleaTokenInfo queryValidFleaTokenInfo(String token) throws CommonException;

    /**
     * 以行级排他锁查询有效的Flea鉴权信息，须在事务内调用
     * <p> 同一令牌的并发请求会在该记录上串行，后到者读到的是前者作废之后的数据，
     * 从而避免一枚令牌被并发使用多次。
     *
     * @param token 鉴权token
     * @return Flea鉴权信息，不存在、已作废或不在生效期内时返回null
     * @throws CommonException 通用异常
     * @since 1.0.0
     */
    FleaTokenInfo lockValidFleaTokenInfo(String token) throws CommonException;
}