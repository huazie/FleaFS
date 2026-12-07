-- ============================================================
-- FleaFS 初始化 - 02 主库 fleafs
-- 内容:
--   一、全局表(运行期读写)
--       flea_file_category  文件类目表
--       flea_category_attr  类目属性表(类目级授权校验依据)
--   二、分表模板表(运行期不读写,仅供 03_fleafs_sharding_init.sql
--       执行 CREATE TABLE ... LIKE 使用)
--       flea_file_attr / flea_file_info / flea_file_version /
--       flea_token_info
--       框架按 fileId/tokenId 路由到 fleafs1~fleafs4 的 *_nn 分表,
--       主库中的无后缀副本只用于统一定义表结构,避免四套脚本重复维护
--   三、种子数据(最小可用)
--       没有类目记录时 uploadAuth 直接失败,没有 AUTH_CHECK_MODE
--       属性时六种操作全部抛 ERROR-SERVICE0000000014,故初始化
--       内置一个「免校验」示例类目,便于装完即验证上传/下载链路
-- 字段口径:
--   · encrypt_type   : AES / DES / NONE(不加密),NONE 时无需密钥
--   · max_file_size  : 单位 MB
--   · operation_state: NULL 表示六种操作全开;非空时按位取
--                      上传/下载/更新/删除/搜索/版本(charAt 从 0 起)
--   · AUTH_CHECK_MODE: 0 不校验 / 1 校验系统用户 / 2 校验操作用户 /
--                      3 两者都校验;可用 _1~_6 后缀按操作细分
-- 时间统一:create_date/effective_date=NOW()(执行时刻)、
--           done_date=NULL、expiry_date=@EXPIRY_DATE(只改一处)
-- ⚠️ 含 DROP TABLE,重复执行会清空重建 fleafs 全部数据
-- ============================================================
SET NAMES utf8;

USE `fleafs`;

-- 失效时间统一变量:只改下面这一行,全部种子行的 expiry_date 即刻生效
SET @EXPIRY_DATE = '2999-12-31 23:59:59';

SET FOREIGN_KEY_CHECKS=0;

-- ============================================================
-- 一、全局表
-- ============================================================

-- ----------------------------
-- Table structure for `flea_file_category`
-- ----------------------------
DROP TABLE IF EXISTS `flea_file_category`;
CREATE TABLE `flea_file_category` (
  `category_id` int(10) NOT NULL COMMENT '类目编号',
  `category_code` varchar(32) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '类目编码',
  `category_name` varchar(64) DEFAULT NULL COMMENT '类目名称',
  `parent_id` int(10) NOT NULL DEFAULT '-1' COMMENT '父类目编号',
  `encrypt_type` varchar(10) NOT NULL COMMENT '文件加密方式【AES、DES、NONE(无需加密)】',
  `max_file_size` bigint(20) NOT NULL DEFAULT '0' COMMENT '文件最大值【单位：MB】',
  `operation_state` varchar(16) DEFAULT NULL COMMENT '操作状态【每一位代表一个文件管理操作的启用状态（0：关闭 1：启用）】',
  `state` tinyint(4) NOT NULL COMMENT '类目状态(0: 删除 1: 正常）',
  `create_date` datetime NOT NULL COMMENT '创建日期',
  `done_date` datetime DEFAULT NULL COMMENT '修改日期',
  `remarks` varchar(1024) DEFAULT NULL COMMENT '备注信息',
  PRIMARY KEY (`category_id`),
  UNIQUE KEY `INDEX_CATEGORY_CODE` (`category_code`) USING BTREE,
  KEY `INDEX_PARENT_ID` (`parent_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

-- ----------------------------
-- Table structure for `flea_category_attr`
-- ----------------------------
DROP TABLE IF EXISTS `flea_category_attr`;
CREATE TABLE `flea_category_attr` (
  `attr_id` int(11) NOT NULL AUTO_INCREMENT COMMENT '属性编号',
  `category_id` int(10) NOT NULL COMMENT '类目编号',
  `attr_code` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '属性码',
  `attr_value` varchar(1024) DEFAULT NULL COMMENT '属性值',
  `attr_desc` varchar(1024) DEFAULT NULL COMMENT '属性描述',
  `state` tinyint(4) NOT NULL COMMENT '属性状态(0: 删除 1: 正常）',
  `create_date` datetime NOT NULL COMMENT '创建日期',
  `done_date` datetime DEFAULT NULL COMMENT '修改日期',
  `effective_date` datetime DEFAULT NULL COMMENT '生效日期',
  `expiry_date` datetime DEFAULT NULL COMMENT '失效日期',
  `remarks` varchar(1024) DEFAULT NULL COMMENT '备注信息',
  PRIMARY KEY (`attr_id`),
  KEY `INDEX_CATEGORY_ID` (`category_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

-- ============================================================
-- 二、分表模板表(结构与各分库的 flea_xxx_nn 分表完全一致)
-- ============================================================

-- ----------------------------
-- Table structure for `flea_file_attr`
-- ----------------------------
DROP TABLE IF EXISTS `flea_file_attr`;
CREATE TABLE `flea_file_attr` (
  `attr_id` int(11) NOT NULL AUTO_INCREMENT COMMENT '属性编号',
  `file_id` varchar(64) NOT NULL COMMENT '文件编号',
  `attr_code` varchar(50) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '属性码',
  `attr_value` varchar(1024) DEFAULT NULL COMMENT '属性值',
  `attr_desc` varchar(1024) DEFAULT NULL COMMENT '属性描述',
  `state` tinyint(4) NOT NULL COMMENT '属性状态(0: 删除 1: 正常）',
  `create_date` datetime NOT NULL COMMENT '创建日期',
  `done_date` datetime DEFAULT NULL COMMENT '修改日期',
  `effective_date` datetime DEFAULT NULL COMMENT '生效日期',
  `expiry_date` datetime DEFAULT NULL COMMENT '失效日期',
  `remarks` varchar(1024) DEFAULT NULL COMMENT '备注信息',
  PRIMARY KEY (`attr_id`),
  KEY `INDEX_FILE_ID` (`file_id`) USING BTREE,
  KEY `INDEX_ATTR_CODE` (`attr_code`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

-- ----------------------------
-- Table structure for `flea_file_info`
-- ----------------------------
DROP TABLE IF EXISTS `flea_file_info`;
CREATE TABLE `flea_file_info` (
  `file_id` varchar(64) NOT NULL COMMENT '文件编号',
  `file_name` varchar(255) DEFAULT NULL COMMENT '文件名称',
  `file_path` varchar(255) DEFAULT NULL COMMENT '文件路径',
  `file_type` varchar(10) NOT NULL COMMENT '文件类型',
  `file_size` bigint(20) NOT NULL COMMENT '文件大小【单位：B】',
  `file_size_desc` varchar(20) DEFAULT NULL COMMENT '文件大小描述',
  `file_version_id` int(11) NOT NULL COMMENT '文件版本编号',
  `file_state` tinyint(2) NOT NULL COMMENT '文件状态【0: 待上传 1：待审核 2：使用中 3：审核不通过 4：逻辑删除】',
  `fastdfs_id` varchar(150) DEFAULT NULL COMMENT 'fastdfs文件编号',
  `secret_key` varchar(50) DEFAULT NULL COMMENT '密钥',
  `user_id` int(11) DEFAULT NULL COMMENT '操作用户编号',
  `system_user_id` int(11) DEFAULT NULL COMMENT '系统用户编号',
  `state` tinyint(4) NOT NULL COMMENT '文件记录状态(0: 删除 1: 正常）',
  `create_date` datetime NOT NULL COMMENT '创建日期',
  `done_date` datetime DEFAULT NULL COMMENT '修改日期',
  `remarks` varchar(1024) DEFAULT NULL COMMENT '备注信息',
  PRIMARY KEY (`file_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

-- ----------------------------
-- Table structure for `flea_file_version`
-- ----------------------------
DROP TABLE IF EXISTS `flea_file_version`;
CREATE TABLE `flea_file_version` (
  `version_id` int(11) NOT NULL AUTO_INCREMENT COMMENT '版本编号',
  `version_code` varchar(20) CHARACTER SET utf8 COLLATE utf8_bin NOT NULL COMMENT '版本编码',
  `version_name` varchar(50) NOT NULL COMMENT '版本名称',
  `version_desc` varchar(255) DEFAULT NULL COMMENT '版本描述',
  `file_id` varchar(64) NOT NULL COMMENT '文件编号',
  `file_name` varchar(255) DEFAULT NULL COMMENT '文件名称',
  `file_path` varchar(255) DEFAULT NULL COMMENT '文件路径',
  `file_type` varchar(10) NOT NULL COMMENT '文件类型',
  `file_size` bigint(20) NOT NULL COMMENT '文件大小【单位：B】',
  `file_size_desc` varchar(20) DEFAULT NULL COMMENT '文件大小描述',
  `file_state` tinyint(2) NOT NULL COMMENT '文件状态【0: 待上传 1：待审核 2：使用中 3：审核不通过 4：逻辑删除】',
  `fastdfs_id` varchar(150) DEFAULT NULL COMMENT 'fastdfs文件编号',
  `secret_key` varchar(50) DEFAULT NULL COMMENT '密钥',
  `user_id` int(11) DEFAULT NULL COMMENT '操作用户编号',
  `system_user_id` int(11) DEFAULT NULL COMMENT '系统用户编号',
  `state` tinyint(4) NOT NULL COMMENT '文件记录状态(0: 删除 1: 正常）',
  `create_date` datetime NOT NULL COMMENT '创建日期',
  `done_date` datetime DEFAULT NULL COMMENT '修改日期',
  `remarks` varchar(1024) DEFAULT NULL COMMENT '备注信息',
  PRIMARY KEY (`version_id`),
  UNIQUE KEY `INDEX_FASTDFS_ID` (`fastdfs_id`) USING BTREE,
  KEY `INDEX_FILE_ID` (`file_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

-- ----------------------------
-- Table structure for `flea_token_info`
-- ----------------------------
DROP TABLE IF EXISTS `flea_token_info`;
CREATE TABLE `flea_token_info` (
  `token_id` varchar(48) NOT NULL COMMENT '鉴权令牌',
  `file_id` varchar(48) NOT NULL COMMENT '文件编号',
  `category_id` int(10) NOT NULL COMMENT '类目编号',
  `operation_type` varchar(16) NOT NULL COMMENT '操作类型',
  `state` tinyint(4) NOT NULL COMMENT '文件记录状态(0: 删除 1: 正常）',
  `user_id` int(11) DEFAULT NULL COMMENT '操作用户编号',
  `system_user_id` int(11) DEFAULT NULL COMMENT '系统用户编号',
  `create_date` datetime NOT NULL COMMENT '创建日期',
  `done_date` datetime DEFAULT NULL COMMENT '修改日期',
  `effective_date` datetime NOT NULL COMMENT '生效日期',
  `expiry_date` datetime NOT NULL COMMENT '失效日期',
  `remarks` varchar(1024) DEFAULT NULL COMMENT '备注信息',
  PRIMARY KEY (`token_id`),
  KEY `INDEX_FILE_ID` (`file_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

-- ============================================================
-- 三、种子数据(最小可用,生产环境请替换为业务类目)
-- ============================================================

-- 示例类目:不加密、单文件上限 100MB、六种操作全开
INSERT INTO `flea_file_category`
  (`category_id`, `category_code`, `category_name`, `parent_id`, `encrypt_type`, `max_file_size`, `operation_state`, `state`, `create_date`, `remarks`)
VALUES
  (1000, 'DEMO', '示例类目', -1, 'NONE', 100, NULL, 1, NOW(), '初始化内置,仅用于装完即验证文件管理链路;业务类目请按实际加密方式与容量上限另建');

-- 类目授权:免校验,否则 uploadAuth 及后续五种操作都会被拦截
INSERT INTO `flea_category_attr`
  (`category_id`, `attr_code`, `attr_value`, `attr_desc`, `state`, `create_date`, `effective_date`, `expiry_date`, `remarks`)
VALUES
  (1000, 'AUTH_CHECK_MODE', '0', '授权校验方式【0：无需校验 1：校验系统用户 2：校验操作用户 3：两者都校验】', 1, NOW(), NOW(), @EXPIRY_DATE, '最小可用配置,按需改为 1/2/3');

-- 按需启用的授权配置示例:
-- · 按操作细分:属性码后缀 _1~_6 依次为 上传/下载/更新/删除/搜索/版本,带后缀优先于通用值
--   INSERT INTO `flea_category_attr` (`category_id`, `attr_code`, `attr_value`, `attr_desc`, `state`, `create_date`, `effective_date`, `expiry_date`)
--   VALUES (1000, 'AUTH_CHECK_MODE_1', '1', '上传需校验系统用户', 1, NOW(), NOW(), @EXPIRY_DATE);
-- · 名单类属性:attr_value 为账户编号(或用户组编号),多个以逗号分隔
--   INSERT INTO `flea_category_attr` (`category_id`, `attr_code`, `attr_value`, `attr_desc`, `state`, `create_date`, `effective_date`, `expiry_date`)
--   VALUES (1000, 'INCLUDE_SYSTEM_USER', '1002', '包含系统用户', 1, NOW(), NOW(), @EXPIRY_DATE);
-- · 加密类目:AES/DES 由代码在上传时自动生成密钥并落 secret_key,无需在此预置
--   INSERT INTO `flea_file_category` (`category_id`, `category_code`, `category_name`, `parent_id`, `encrypt_type`, `max_file_size`, `operation_state`, `state`, `create_date`)
--   VALUES (1001, 'DOC', '文档类目', -1, 'AES', 50, '111111', 1, NOW());

SET FOREIGN_KEY_CHECKS=1;
