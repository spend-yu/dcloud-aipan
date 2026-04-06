package net.xdclass.dcloud_aipan.controller.req;

import lombok.Data;
import lombok.experimental.Accessors;
import org.springframework.web.multipart.MultipartFile;

@Data
@Accessors(chain = true)
public class FileUploadReq {

    /**
     * 文件名
     */
    private String fileName;

    /**
     * 唯一标识
     */
    private String identifier;

    /**
     * 账号id
     */
    private Long accountId;

    /**
     * 父级id
     */
    private Long parentId;

    /**
     * 文件大小
     */
    private Long fileSize;

    /**
     * 文件
     */
    private MultipartFile file;
}
