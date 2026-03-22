package net.xdclass.dcloud_aipan.config;

public class AccountConfig {
    /**
     * 账号密码加密
     */
    public final static String ACCOUNT_SALT = "xdclass.net168";

    /**
     * 默认存储空间 100MB
     */

    public final static long DEFAULT_BUCKET_SIZE = 1024 * 1024 * 100L;

    /**
     * 根文件夹名称
     */
    public final static String ROOT_FOLDER_NAME = "全部文件夹";

    /**
     * 根文件夹的父级ID
     *
     */
    public final static long ROOT_PARENT_ID = 0L;
}
