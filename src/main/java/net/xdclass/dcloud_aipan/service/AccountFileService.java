package net.xdclass.dcloud_aipan.service;

import net.xdclass.dcloud_aipan.controller.req.*;
import net.xdclass.dcloud_aipan.dto.AccountFileDTO;
import net.xdclass.dcloud_aipan.dto.FolderTreeNodeDTO;

import java.util.List;

public interface AccountFileService {

    /**
     * 获取文件列表
     * @param accountId
     * @param parentId
     * @return
     */
    List<AccountFileDTO> listFile(Long accountId, Long parentId);

    /**
     * 创建文件夹
     * @param req
     */
    Long createFolder(FolderCreateReq req);

    /**
     * 重命名文件
     * @param req
     */
    void renameFile(FileUpdateReq req);

    /**
     * 文件树
     * @param accountId
     * @param parentId
     * @return
     */
    List<FolderTreeNodeDTO> folderTree(Long accountId, long l);

    /**
     * 普通小文件上传
     * @param req
     */
    void fileUpload(FileUploadReq req);

    /**
     * 批量移动文件
     * @param req
     */
    void moveBatch(FileBatchReq req);

    /**
     * 批量删除文件
     * @param req
     */
    void delBatch(FileDelReq req);

    /**
     * 批量复制文件
     * @param req
     */
    void copyBatch(FileBatchReq req);

    /**
     * 文件秒传接口
     * @param req
     * @return
     */
    Boolean secondUpload(FileSecondUploadReq req);

}
