package net.xdclass.dcloud_aipan.service;

import net.xdclass.dcloud_aipan.controller.req.FolderCreateReq;

public interface AccountFileService {

    /**
     * 创建文件夹
     * @param creatRootFolderReq
     */
    void createFolder(FolderCreateReq creatRootFolderReq);

}
