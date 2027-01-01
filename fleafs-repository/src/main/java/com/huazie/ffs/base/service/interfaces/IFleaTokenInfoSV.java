package com.huazie.ffs.base.service.interfaces;

import com.huazie.ffs.base.entity.FleaTokenInfo;
import com.huazie.ffs.common.OperateTypeEnum;
import com.huazie.fleaframework.common.exceptions.CommonException;
import com.huazie.fleaframework.db.jpa.service.interfaces.IAbstractFleaJPASV;

import java.util.Map;

/**
 * Flea鉴权信息SV层接口定义
 *
 * @author huazie
 * @version 1.0.0
 * @since 1.0.0
 */
public interface IFleaTokenInfoSV extends IAbstractFleaJPASV<FleaTokenInfo> {

    /**
     * 生成鉴权Token
     *
     * @return 鉴权Token
     * @since 1.0.0
     */
    String generateToken();

    /**
     * 生成token鉴权信息
     *
     * @param token           鉴权token
     * @param fileId          文件编号
     * @param categoryId      类目编号
     * @param operateTypeEnum 操作类型
     * @param extendMap       扩展Map
     * @throws CommonException 通用异常
     * @since 1.0.0
     */
    void saveFleaTokenInfo(String token, String fileId, Long categoryId, OperateTypeEnum operateTypeEnum, Map<String, Object> extendMap) throws CommonException;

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
     * 校验并消费鉴权令牌（令牌一次性使用），须在事务内调用
     * <p> 先以行级排他锁读取令牌，再立即将其作废，因此：
     * 一是令牌只认签发时的操作类型，二是同一令牌的并发请求会被串行，后到者读到的已是作废记录。
     * 后续业务失败回滚时，本次作废一并回滚，令牌仍可重试使用。
     *
     * @param token           鉴权token
     * @param operateTypeEnum 当前操作类型
     * @return 已作废的Flea鉴权信息
     * @throws CommonException 通用异常
     * @since 1.0.0
     */
    FleaTokenInfo consumeValidFleaTokenInfo(String token, OperateTypeEnum operateTypeEnum) throws CommonException;
}