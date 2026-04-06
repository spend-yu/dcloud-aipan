package net.xdclass.dcloud_aipan.service;

import net.xdclass.dcloud_aipan.controller.req.FileChunkInitTaskReq;
import net.xdclass.dcloud_aipan.dto.FileChunkDTO;

public interface FileChunkService {
    /**
     * 1-创建分片上传任务
     */
    FileChunkDTO initFileChunkTask(FileChunkInitTaskReq req);
}
