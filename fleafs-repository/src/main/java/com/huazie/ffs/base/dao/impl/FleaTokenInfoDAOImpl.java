package com.huazie.ffs.base.dao.impl;

import com.huazie.ffs.base.FleaFSEntityConstants;
import com.huazie.ffs.base.dao.interfaces.IFleaTokenInfoDAO;
import com.huazie.ffs.base.entity.FleaTokenInfo;
import com.huazie.fleaframework.common.EntityStateEnum;
import com.huazie.fleaframework.common.exceptions.CommonException;
import com.huazie.fleaframework.common.util.CollectionUtils;
import com.huazie.fleaframework.common.util.DateUtils;
import com.huazie.fleaframework.common.util.ObjectUtils;
import com.huazie.fleaframework.db.jpa.persistence.FleaEntityManager;
import org.eclipse.persistence.internal.jpa.FleaEntityManagerImpl;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.LockModeType;
import java.util.Date;
import java.util.List;

/**
 * Flea鉴权信息DAO层实现类
 *
 * @author huazie
 * @version 1.0.0
 * @since 1.0.0
 */
@Repository("fleaTokenInfoDAO")
public class FleaTokenInfoDAOImpl extends FleaFSDAOImpl<FleaTokenInfo> implements IFleaTokenInfoDAO {

    @Override
    public FleaTokenInfo queryValidFleaTokenInfo(String token) throws CommonException {
        Date currentDate = DateUtils.getCurrentTime();

        List<FleaTokenInfo> fleaTokenInfos = this.getQuery(null).initQueryEntity(new FleaTokenInfo(token))
                .equal(FleaFSEntityConstants.TokenInfoEntityConstants.E_TOKEN_ID, token)
                .equal(FleaFSEntityConstants.E_STATE, EntityStateEnum.IN_USE.getState())
                .lessThan(FleaFSEntityConstants.E_EFFECTIVE_DATE, currentDate)
                .greaterThan(FleaFSEntityConstants.E_EXPIRY_DATE, currentDate).getResultList();

        return CollectionUtils.getFirstElement(fleaTokenInfos, FleaTokenInfo.class);
    }

    @Override
    public FleaTokenInfo lockValidFleaTokenInfo(String token) throws CommonException {
        FleaTokenInfo fleaTokenInfo = lockFleaTokenInfo(token);
        return isValid(fleaTokenInfo) ? fleaTokenInfo : null;
    }

    /**
     * 以行级排他锁按主键读取鉴权信息
     * <p> 分库分表的路由与框架自身的 find 走同一条路径（先由实体上的分片键算出分表信息，
     * 再交给分库下的实体管理器），只是额外指定 {@code PESSIMISTIC_WRITE}，
     * 对应 InnoDB 的 {@code SELECT ... FOR UPDATE}，锁在事务结束时释放。
     *
     * @param token 鉴权token
     * @return Flea鉴权信息，不存在时返回null
     * @throws CommonException 通用异常
     * @since 1.0.0
     */
    private FleaTokenInfo lockFleaTokenInfo(String token) throws CommonException {
        FleaTokenInfo splitKey = new FleaTokenInfo(token);
        EntityManager entityManager = getEntityManager(splitKey);
        return FleaEntityManagerImpl.getFleaEntityManagerImpl(entityManager).find(FleaTokenInfo.class, token,
                LockModeType.PESSIMISTIC_WRITE, FleaEntityManager.getSplitTable(splitKey));
    }

    /**
     * 判断鉴权信息是否处于可用状态，条件与 {@link #queryValidFleaTokenInfo(String)} 的查询条件等价
     *
     * @param fleaTokenInfo Flea鉴权信息
     * @return true：可用，false：不存在、已作废或不在生效期内
     * @since 1.0.0
     */
    private boolean isValid(FleaTokenInfo fleaTokenInfo) {
        if (ObjectUtils.isEmpty(fleaTokenInfo)) {
            return false;
        }
        Integer state = fleaTokenInfo.getState();
        Date effectiveDate = fleaTokenInfo.getEffectiveDate();
        Date expiryDate = fleaTokenInfo.getExpiryDate();
        if (ObjectUtils.isEmpty(state) || ObjectUtils.isEmpty(effectiveDate) || ObjectUtils.isEmpty(expiryDate)) {
            return false;
        }
        Date currentDate = DateUtils.getCurrentTime();
        return EntityStateEnum.IN_USE.getState() == state
                && currentDate.after(effectiveDate) && currentDate.before(expiryDate);
    }
}