package net.xdclass.dcloud_aipan.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import net.xdclass.dcloud_aipan.component.StoreEngine;
import net.xdclass.dcloud_aipan.controller.req.*;
import net.xdclass.dcloud_aipan.dto.AccountFileDTO;
import net.xdclass.dcloud_aipan.dto.FileChunkDTO;
import net.xdclass.dcloud_aipan.dto.FolderTreeNodeDTO;
import net.xdclass.dcloud_aipan.interceptor.LoginInterceptor;
import net.xdclass.dcloud_aipan.service.AccountFileService;
import net.xdclass.dcloud_aipan.service.FileChunkService;
import net.xdclass.dcloud_aipan.service.FileService;
import net.xdclass.dcloud_aipan.until.JsonData;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping( "api/file/v1")
public class AccountFileController {

    @Autowired
    private FileService fileService;
    @Autowired
    private AccountFileService accountFileService;

    @Autowired
    private FileChunkService fileChunkService;

    @Autowired
    private StoreEngine fileStoreEngine;

    /**
     * 查询文件列表接口
     */
    @GetMapping("list")
    public JsonData list(@RequestParam(value = "parent_id")Long parentId){

        Long accountId = LoginInterceptor.threadLocal.get().getId();
        List<AccountFileDTO> list = accountFileService.listFile(accountId, parentId);

        return JsonData.buildSuccess(list);
    }

    @GetMapping("create_folder")
    public JsonData createfolder(@RequestParam FolderCreateReq req){

        Long accountId = LoginInterceptor.threadLocal.get().getId();
        req.setAccountId(accountId);
        accountFileService.createFolder(req);

        return JsonData.buildSuccess();
    }


    /**
     * 文件重命名
     */
    @PostMapping("rename_file")
    public JsonData renameFile(@RequestBody FileUpdateReq req){

        Long accountId = LoginInterceptor.threadLocal.get().getId();
        req.setAccountId(accountId);
        accountFileService.renameFile(req);


        return JsonData.buildSuccess();
    }

    /**
     * 查询文件树接口
     */
    @GetMapping("/folder/tree")
    public JsonData folderTree(){

        Long accountId = LoginInterceptor.threadLocal.get().getId();
        List<FolderTreeNodeDTO> list = accountFileService.folderTree(accountId, 0L);

        return JsonData.buildSuccess(list);
    }

    /**
     * 普通小文件上传接口
     */
    @PostMapping("upload")
    @Operation(summary = "普通小文件上传接口",description = "普通小文件上传接口")
    public JsonData upload(FileUploadReq req){

        req.setAccountId(LoginInterceptor.threadLocal.get().getId());
        accountFileService.fileUpload(req);

        return JsonData.buildSuccess();
    }

    /**
     * 文件批量移动
     */
    @PostMapping("move_batch")
    @Operation(summary = "文件批量移动",description = "文件批量移动")
    public JsonData moveBatch(
            @Parameter(description = "文件批量移动",required = true)
            @RequestBody FileBatchReq req){

        req.setAccountId(LoginInterceptor.threadLocal.get().getId());
        accountFileService.moveBatch( req);

        return JsonData.buildSuccess();
    }


    /**
     * 文件批量删除
     */
    @PostMapping("del_batch")
    public JsonData delBatch(@RequestBody FileDelReq req){
        req.setAccountId(LoginInterceptor.threadLocal.get().getId());
        accountFileService.delBatch(req);
        return JsonData.buildSuccess();
    }


    /**
     * 文件复制
     *
     */
    @PostMapping("copy_batch")
    @Operation(summary = "文件批量复制",description = "文件批量复制")
    public JsonData copyBatch(
            @Parameter(description = "文件批量复制",required = true)
            @RequestBody FileBatchReq req){

        req.setAccountId(LoginInterceptor.threadLocal.get().getId());
        accountFileService.copyBatch(req);

        return JsonData.buildSuccess();
    }

    /**
     * 文件秒传接口
     * true表示秒传成功，false表示失败，重新调用上传接口
     */
    @PostMapping("second_upload")
    public JsonData secondUpload(@RequestBody FileSecondUploadReq req){
        req.setAccountId(LoginInterceptor.threadLocal.get().getId());
        Boolean flag = accountFileService.secondUpload(req);
        return JsonData.buildSuccess(flag);
    }

    /**
     * 1-创建分片上传任务
     */
    @PostMapping("init_file_chunk_task")
    public JsonData initFileChunkTask(@RequestBody FileChunkInitTaskReq req) {
        req.setAccountId(LoginInterceptor.threadLocal.get().getId());
        FileChunkDTO fileChunkDTO = fileChunkService.initFileChunkTask(req);
        return JsonData.buildSuccess(fileChunkDTO);
    }


}
