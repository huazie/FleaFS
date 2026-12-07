-- ============================================================
-- FleaFS 初始化 - 01 建库
-- 创建主库 fleafs、4 个分库 fleafs1~fleafs4,以及框架库
--       fleafsconfig(Jersey 资源/配置数据) 与 fleaauth(授权数据)
-- 字符集:utf8(与 flea-framework 建表脚本保持一致,MySQL 5.7+)
-- 说明:
--     · 已存在则跳过,可重复执行,不会动库里已有数据
--     · fleafsconfig / fleaauth 只建库不建表,表结构分别来自
--       flea-framework 的 flea-core/fleaconfig.sql 与
--       flea-auth/fleaauth.sql(见 sql/README.md 的执行顺序)
--     · 分库数量需与 fleafs-config/src/main/resources/flea/db/
--       flea-lib-split.xml 的 count="4" 保持一致,改数量要同步改
--       03_fleafs_sharding_init.sql 的循环上界和 persistence.xml
-- ============================================================
SET NAMES utf8;

CREATE DATABASE IF NOT EXISTS `fleafs`        DEFAULT CHARACTER SET utf8 COLLATE utf8_general_ci;
CREATE DATABASE IF NOT EXISTS `fleafs1`       DEFAULT CHARACTER SET utf8 COLLATE utf8_general_ci;
CREATE DATABASE IF NOT EXISTS `fleafs2`       DEFAULT CHARACTER SET utf8 COLLATE utf8_general_ci;
CREATE DATABASE IF NOT EXISTS `fleafs3`       DEFAULT CHARACTER SET utf8 COLLATE utf8_general_ci;
CREATE DATABASE IF NOT EXISTS `fleafs4`       DEFAULT CHARACTER SET utf8 COLLATE utf8_general_ci;
CREATE DATABASE IF NOT EXISTS `fleafsconfig`  DEFAULT CHARACTER SET utf8 COLLATE utf8_general_ci;
CREATE DATABASE IF NOT EXISTS `fleaauth`      DEFAULT CHARACTER SET utf8 COLLATE utf8_general_ci;
