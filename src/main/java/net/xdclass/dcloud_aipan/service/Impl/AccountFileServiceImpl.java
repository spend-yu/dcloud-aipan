package net.xdclass.dcloud_aipan.service.Impl;

import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import lombok.extern.slf4j.Slf4j;
import net.xdclass.dcloud_aipan.component.StoreEngine;
import net.xdclass.dcloud_aipan.config.MinioConfig;
import net.xdclass.dcloud_aipan.controller.req.*;
import net.xdclass.dcloud_aipan.dto.AccountFileDTO;
import net.xdclass.dcloud_aipan.dto.FolderTreeNodeDTO;
import net.xdclass.dcloud_aipan.enums.BizCodeEnum;
import net.xdclass.dcloud_aipan.enums.FileTypeEnum;
import net.xdclass.dcloud_aipan.enums.FolderFlagEnum;
import net.xdclass.dcloud_aipan.exception.BizException;
import net.xdclass.dcloud_aipan.mapper.AccountFileMapper;
import net.xdclass.dcloud_aipan.mapper.FileMapper;
import net.xdclass.dcloud_aipan.mapper.StorageMapper;
import net.xdclass.dcloud_aipan.model.AccountFileDO;
import net.xdclass.dcloud_aipan.model.FileDO;
import net.xdclass.dcloud_aipan.model.StorageDO;
import net.xdclass.dcloud_aipan.service.AccountFileService;
import net.xdclass.dcloud_aipan.until.CommonUtil;
import net.xdclass.dcloud_aipan.until.SpringBeanUtil;
import org.checkerframework.checker.units.qual.A;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class AccountFileServiceImpl implements AccountFileService {


    @Autowired
    private AccountFileMapper accountFileMapper;

    @Autowired
    private StoreEngine fileStoreEngine;

    @Autowired
    private MinioConfig minioConfig;

    @Autowired
    private FileMapper fileMapper;

    @Autowired
    private StorageMapper storageMapper;

    /**
     * 查询文件列表接口
     * @param accountId
     * @param parentId
     * @return
     */
    @Override
    public List<AccountFileDTO> listFile(Long accountId, Long parentId) {

        List<AccountFileDO> accountFileDOList = accountFileMapper.selectList(new QueryWrapper<AccountFileDO>()
                .eq("account_id", accountId).eq("parent_id", parentId).orderByDesc("is_dir")
                .orderByDesc("gmt_creat")

        );
        return SpringBeanUtil.copyProperties(accountFileDOList, AccountFileDTO.class);
    }

    /**
     * 创建文件夹接口
     * @param req
     */
    @Override
    public Long createFolder(FolderCreateReq req) {
        AccountFileDTO accountFileDTO = AccountFileDTO.builder()
                .parentId(req.getParentId())
                .fileName(req.getFolderName())
                .isDir(FolderFlagEnum.YES.getCode())
                .build();


        return saveAccountFile(accountFileDTO);

    }

    /**
     * 文件重命名
     * 1.id是否存在
     * 2.新旧名称不能一样
     * 3.同层名称也不能一样
     * @param req
     */
    @Override
    public void renameFile(FileUpdateReq req) {

        AccountFileDO accountFileDO = accountFileMapper.selectOne(new QueryWrapper<AccountFileDO>().eq("id", req.getFileId())
                .eq("account_id", req.getAccountId()));
        if(accountFileDO == null){
            log.info("文件不存在");
            throw new BizException(BizCodeEnum.FILE_NOT_EXISTS);
        }else {
            if (Objects.equals(accountFileDO.getFileName(), req.getNewFileName())){
                log.info("新旧名称不能一样");
                throw new BizException(BizCodeEnum.FILE_RENAME_REPEAT);
            }
            //同层名称不能一样
            Long selectCount= accountFileMapper.selectCount(new QueryWrapper<AccountFileDO>().eq("account_id", req.getAccountId())
                    .eq("parent_id", accountFileDO.getParentId())
                    .eq("file_name", req.getNewFileName()));

            if (selectCount > 0){
                log.info("同层名称不能一样");
                throw new BizException(BizCodeEnum.FILE_RENAME_REPEAT);
            }else {
                accountFileDO.setFileName(req.getNewFileName());
                accountFileMapper.updateById(accountFileDO);
            }
        }

    }

    /**
     * 查询文件树（非递归方式）
     * 1.查询用户全部文件夹
     * 2.拼装文件树
     * @param accountId
     * @param l
     * @return
     */
    @Override
    public List<FolderTreeNodeDTO> folderTree(Long accountId, long l) {

        List<AccountFileDO> folderList = accountFileMapper.selectList(new QueryWrapper<AccountFileDO>()
                .eq("account_id", accountId)
                .eq("is_dir", FolderFlagEnum.YES.getCode()));

        if (CollectionUtils.isEmpty(folderList)){
            return List.of();
        }

        //构建一个map，key是文件ID value是文件对象，相当于一个数据源
        Map<Long, FolderTreeNodeDTO> folderMap = folderList.stream()
                .collect(Collectors.toMap(AccountFileDO::getId, accountFileDO ->
                        FolderTreeNodeDTO.builder()
                                .id(accountFileDO.getId())
                                .parentId(accountFileDO.getParentId())
                                .label(accountFileDO.getFileName())
                                .children(new ArrayList<>())
                                .build()
                ));

        //构建文件树，遍历数据源，为每个文件夹找到其子文件夹
        for (FolderTreeNodeDTO node : folderMap.values()){
            Long parentId = node.getParentId();

            if (parentId != null && folderMap.containsKey(parentId)){
                //获取父文件夹
                FolderTreeNodeDTO parentNode = folderMap.get(parentId);
                //获取父文件夹的子节点位置
                List<FolderTreeNodeDTO> children = parentNode.getChildren();
                //添加子节点到对应的文件夹
                children.add(node);
            }
        }

        //过滤根节点，即parentId为0的
        List<FolderTreeNodeDTO> rootFolderList = folderMap.values().stream()
                .filter(node -> Objects.equals(node.getParentId(), 0L))
                .collect(Collectors.toList());

        return rootFolderList;

    }

    /**
     * 文件上传
     * 1.上传到存储引擎
     * 2.保存文件关系
     * 3.保存账号与文件的关系
     * @param req
     */
    @Override
    public void fileUpload(FileUploadReq req) {

        boolean storageEnough = checkAndUpdateCapacity(req.getAccountId(),req.getFileSize());
        if (storageEnough){
            //上传到存储引擎
            String storeFileObjectKey = storeFile( req);
            //保存文件关系 保存账号与文件的关系
            saveFileAndAccountFile(req, storeFileObjectKey);
        }else {
            throw new BizException(BizCodeEnum.FILE_STORAGE_NOT_ENOUGH);
        }




    }

    /**
     * 检查存储空间和更新存储空间
     * @param accountId
     * @param fileSize
     * @return
     */
    private boolean checkAndUpdateCapacity(Long accountId, Long fileSize) {

        StorageDO storageDO = storageMapper.selectOne(new QueryWrapper<StorageDO>().eq("account_id", accountId));
        Long totalSize = storageDO.getTotalSize();
        if (storageDO.getUsedSize()+fileSize <= totalSize){
            storageDO.setUsedSize(storageDO.getUsedSize()+fileSize);
            storageMapper.updateById(storageDO);
            return true;
        }else {
            return false;
        }
    }

    /**
     * 批量移动文件
     * 1.检查被移动的文件id是否合法
     * 2.检查目标文件夹id是否合法
     * 3.批量移动文件到目标文件夹
     *
     * @param req
     */
    @Override
    public void moveBatch(FileBatchReq req) {

        //检查被移动的文件id是否合法
        List<AccountFileDO> accountFileDOList = checkFileIdLegal(req.getFileIds(), req.getAccountId());

        //检查目标文件夹id是否合法
        checkTargetParentIdLegal(req);


        //批量移动文件到目标文件夹
        accountFileDOList.forEach(this::processFileNameDuplicate);

        //更新文件或者文件夹的parent_id为目标文件夹的id
        UpdateWrapper<AccountFileDO> updateWrapper = new UpdateWrapper<>();
        updateWrapper.in("id", req.getFileIds())
                .set("parent_id", req.getTargetParentId());
        int updateCount = accountFileMapper.update(null, updateWrapper);

        if (updateCount != req.getFileIds().size()){
            throw new BizException(BizCodeEnum.FILE_BATCH_UPDATE_ERROR);
        }

    }

    /**
     * 批量删除文件
     * 1.检查文件ID是否合法，文件是否属于当前用户
     * 2.需要判断文件是否为文件夹，文件夹的话需要递归获取子文件夹的id，然后进行批量删除
     * 3.需要更新存储空间使用情况
     * 4.批量删除文件，考虑回收站如何设计
     * @param req
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delBatch(FileDelReq req) {

        //1.检查文件ID是否合法，文件是否属于当前用户
        List<AccountFileDO> accountFileDOList = checkFileIdLegal(req.getFileIds(), req.getAccountId());

        //2.需要判断文件是否为文件夹，文件夹的话需要递归获取子文件夹的id，然后进行批量删除
        List<AccountFileDO> storeAccountFileDOList = new ArrayList<>();
        findAllAccountFileDOWithRecur(storeAccountFileDOList,accountFileDOList, false);

        //拿到全部文件id列表
        List<Long> allFileIds = storeAccountFileDOList.stream().map(AccountFileDO::getId).collect(Collectors.toList());

        //需要更新存储空间使用情况
        long allFileSize = storeAccountFileDOList.stream()
                .filter(file -> file.getIsDir().equals(FolderFlagEnum.NO.getCode()))
                .mapToLong(AccountFileDO::getFileId).sum();

        StorageDO storageDO = storageMapper.selectOne(new QueryWrapper<StorageDO>().eq("account_id", req.getAccountId()));
        storageDO.setUsedSize(storageDO.getUsedSize() - allFileSize);
        storageMapper.updateById(storageDO);

        //批量删除文件，考虑回收站如何设计
        accountFileMapper.deleteBatchIds(allFileIds);

    }

    /**
     * 批量复制文件
     * 检查被转移的文件ID是否合法
     *
     * 检查目标文件夹ID是否合法
     *
     * 执行拷贝，递归查找【差异点，ID是全新的】
     *
     * 计算存储空间大小，检查是否足够【差异点，空间需要检查】
     *
     * 存储相关记录
     * @param req
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void copyBatch(FileBatchReq req) {
//检查被转移的文件ID是否合法
        List<AccountFileDO> accountFileDOList = checkFileIdLegal(req.getFileIds(), req.getAccountId());

        //检查目标文件夹ID是否合法
        checkTargetParentIdLegal(req);

        //执行拷贝，递归查找
        List<AccountFileDO> newAccountFileDOList = findBatchCopyFileWithRecur(accountFileDOList, req.getTargetParentId());

        //计算存储空间大小，检查是否足够
        if (!checkAndUpdateCapacity(req.getAccountId(), newAccountFileDOList.stream()
                .filter(file -> file.getIsDir().equals(FolderFlagEnum.NO.getCode()))
                .mapToLong(AccountFileDO::getFileSize).sum())) {
            throw new BizException(BizCodeEnum.FILE_STORAGE_NOT_ENOUGH);
        }

        //存储
        accountFileMapper.insertFileBatch(newAccountFileDOList);

    }

    /**
     * 文件秒传
     * 1.检查文件是否存在
     * 2.检查空间是否足够
     * 3.建立联系
     * @param req
     * @return
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean secondUpload(FileSecondUploadReq req) {
        //检查是否有这个文件存储
        FileDO fileDO = fileMapper.selectOne(new QueryWrapper<FileDO>().eq("file_identifier", req.getIdentifier()));
        //账号的存储空间检查
        if (fileDO != null && checkAndUpdateCapacity(req.getAccountId(), fileDO.getFileSize())) {
            //处理文件秒传
            AccountFileDTO accountFileDTO = new AccountFileDTO();
            accountFileDTO.setAccountId(req.getAccountId());
            accountFileDTO.setParentId(req.getParentId());
            accountFileDTO.setFileName(req.getFileName());
            accountFileDTO.setFileSize(fileDO.getFileSize());
            accountFileDTO.setFileSuffix(fileDO.getFileSuffix());
            accountFileDTO.setFileId(fileDO.getId());
            //accountFileDTO.setFileType(fileDO.getFileType());
            accountFileDTO.setDel(false);
            accountFileDTO.setIsDir(FolderFlagEnum.NO.getCode());

            //保存关联文件关系，里面有做相关权限检查
            saveAccountFile(accountFileDTO);
            return true;
        }
        return false;
    }

    /**
     * 包括递归处理，生成新的id
     * @param accountFileDOList
     * @param targetParentId
     * @return
     */
    private List<AccountFileDO> findBatchCopyFileWithRecur(List<AccountFileDO> accountFileDOList, Long targetParentId) {

        List<AccountFileDO> newAccountFileDOList = new ArrayList<>();

        accountFileDOList.forEach(accountFileDO -> doCopyChildRecord(newAccountFileDOList, accountFileDO, targetParentId));

        return newAccountFileDOList;
    }

    /**
     * 递归处理包括子文件夹
     * @param newAccountFileDOList
     * @param accountFileDO
     * @param targetParentId
     */
    private void doCopyChildRecord(List<AccountFileDO> newAccountFileDOList, AccountFileDO accountFileDO, Long targetParentId) {

        //保存旧id方便查找子文件夹
        Long oldAccountFileDO = accountFileDO.getId();
        //创建新id
        accountFileDO.setId(IdUtil.getSnowflakeNextId());
        accountFileDO.setParentId(targetParentId);
        accountFileDO.setGmtModified(null);
        accountFileDO.setGmtCreate(null);

        //处理重复文件名
        processFileNameDuplicate(accountFileDO);
        newAccountFileDOList.add(accountFileDO);

        //判断是文件还是文件夹
        if (Objects.equals(accountFileDO.getIsDir(), FolderFlagEnum.YES.getCode())) {
            //继续获取子文件列表
            List <AccountFileDO> childAccountFileDOList = findChildAccountFile(accountFileDO.getAccountId(),oldAccountFileDO);
            if (CollectionUtils.isEmpty(childAccountFileDOList)){
                return;
            }
            //递归处理
            childAccountFileDOList.forEach(childAccountFileDO ->
                    doCopyChildRecord(newAccountFileDOList, childAccountFileDO, accountFileDO.getId()));
        }


    }

    /**
     * 获取子文件列表,不递归
     * @param accountId
     * @param parentId
     * @return
     */
    private List<AccountFileDO> findChildAccountFile(Long accountId, Long parentId) {

        List<AccountFileDO> accountFileDOList = accountFileMapper.selectList(new QueryWrapper<AccountFileDO>()
                .eq("account_id", accountId)
                .eq("parent_id", parentId));

        return accountFileDOList ;

    }

    /**
     * 检查目标文件夹ID是否合法,包括子文件夹
     * 1、目标的文件ID不能是文件
     * 2、要操作的文件列表不能包括目标文件ID
     * @param req
     */
    private void checkTargetParentIdLegal(FileBatchReq req) {
        //目标的文件ID不能是文件
        AccountFileDO targetAccountFileDO = accountFileMapper.selectOne(new QueryWrapper<AccountFileDO>()
                .eq("id", req.getTargetParentId())
                .eq("is_dir", FolderFlagEnum.YES.getCode())
                .eq("account_id", req.getAccountId()));
        if(targetAccountFileDO == null){
            log.error("目标文件ID不是文件，需要是文件夹，targetParentId={}", req.getTargetParentId());
            throw new BizException(BizCodeEnum.FILE_TARGET_PARENT_ILLEGAL);
        }

        /**
         * 要操作的文件列表不能包括目标文件ID
         * 思路
         * 1、查询批量操作的文件夹和文件夹，递归处理
         * 2、判断是否在里面
         */
        List<AccountFileDO> prepareAccountFileDOList = accountFileMapper.selectList(new QueryWrapper<AccountFileDO>()
                .in("id", req.getFileIds())
                .eq("account_id", req.getAccountId()));

        //定义一个容器，存储全部文件夹，包括子文件夹
        List<AccountFileDO> allAccountFileDOList = new ArrayList<>();
        //递归查找全部子文件夹
        findAllAccountFileDOWithRecur(allAccountFileDOList,prepareAccountFileDOList,false);

        //判断是否在里面
        if(allAccountFileDOList.stream().anyMatch(accountFileDO -> Objects.equals(accountFileDO.getId(), req.getTargetParentId()))){
            log.error("目标文件ID不能是文件，需要是文件夹，targetParentId={}", req.getTargetParentId());
            throw new BizException(BizCodeEnum.FILE_TARGET_PARENT_ILLEGAL);
        }

    }

    /**
     * 递归查找
     * @param allAccountFileDOList
     * @param prepareAccountFileDOList
     * @param onlyFolder
     */
    private void findAllAccountFileDOWithRecur(List<AccountFileDO> allAccountFileDOList, List<AccountFileDO> prepareAccountFileDOList, boolean onlyFolder) {

        for (AccountFileDO accountFileDO : prepareAccountFileDOList){
            if (Objects.equals(accountFileDO.getIsDir(), FolderFlagEnum.YES.getCode())){
                //递归处理
                List<AccountFileDO> childAccountFileDOList = accountFileMapper.selectList(new QueryWrapper<AccountFileDO>()
                        .eq("parent_id", accountFileDO.getId()));

                findAllAccountFileDOWithRecur(allAccountFileDOList,childAccountFileDOList,onlyFolder);
            }

            //如果通过onlyfolder是true，只存储文件夹到allAccountFileDOList中，否则都存储到allAccountFileDOList中
            if (!onlyFolder || Objects.equals(accountFileDO.getIsDir(), FolderFlagEnum.YES.getCode())){
                allAccountFileDOList.add(accountFileDO);
            }
        }



    }

    /**
     * 检查被移动的文件id是否合法
     * @param fileIds
     * @param accountId
     * @return
     */
    private List<AccountFileDO> checkFileIdLegal(List<Long> fileIds, Long accountId) {

        List<AccountFileDO> accountFileDOList = accountFileMapper.selectList(new QueryWrapper<AccountFileDO>()
                .eq("account_id", accountId)
                .in("id", fileIds));

        if (accountFileDOList.size() != fileIds.size()){
            log.error("文件id数量不合法,ids={}", fileIds);
            throw new BizException(BizCodeEnum.FILE_BATCH_UPDATE_ERROR);
        }

        return accountFileDOList;

    }

    /**
     * 保存文件和帐号文件的关系到数据库
     * @param
     * @return
     */
    public void saveFileAndAccountFile(FileUploadReq req, String storeFileObjectKey) {
        //保存文件
        FileDO fileDO = saveFile(req, storeFileObjectKey);

        //保存文件账号关系
        AccountFileDTO.builder()
                .accountId(req.getAccountId())
                .parentId(req.getParentId())
                .fileId(fileDO.getId())
                .fileName(req.getFileName())
                .isDir(FolderFlagEnum.NO.getCode())
                .fileSuffix(fileDO.getFileSuffix())
                .fileSize(fileDO.getFileSize())
                .fileType(FileTypeEnum.fromExtension(fileDO.getFileSuffix()).name ())
                .build();
    }

    private FileDO saveFile(FileUploadReq req, String storeFileObjectKey) {
        FileDO fileDO= new FileDO();
        fileDO.setFileName(req.getFileName());
        fileDO.setAccountId(req.getAccountId());
        fileDO.setFileSize(req.getFile() != null ? req.getFile().getSize(): req.getFileSize());
        fileDO.setFileSuffix(CommonUtil.getFileSuffix(req.getFileName()));
        fileDO.setObjectKey(storeFileObjectKey);
        fileDO.setIdentifier(req.getIdentifier());
        fileMapper.insert(fileDO);
        return fileDO;


    }

    /**
     * 上传文件到存储引擎
     * 然后返回存储路径
     * @param req
     * @return
     */
    private String storeFile(FileUploadReq req) {

        String objectKey = CommonUtil.getFilePath(req.getFileName());
        fileStoreEngine.upload(minioConfig.getBucketName(), objectKey, req.getFile());
        return objectKey;

    }

    /**
     * 处理用户和文件的关系，存储文件和文件夹都是可以的
     *
     * 1、检查父文件是否存在
     * 2、检查文件是否重复
     * 3、保存相关文件关系
     *
     * @param accountFileDTO
     * @return
     */
    private Long saveAccountFile(AccountFileDTO accountFileDTO) {
        //检查父文件是否存在
        checkParentFileId(accountFileDTO);

        AccountFileDO accountFileDO = SpringBeanUtil.copyProperties(accountFileDTO, AccountFileDO.class);

        //检查文件是否重复 aa  aa(1) aa(2)
        processFileNameDuplicate(accountFileDO);

        //保存相关文件关系
        accountFileMapper.insert(accountFileDO);

        return accountFileDO.getId();
    }

    /**
     * 处理文件是否重复,
     *  文件夹重复和文件名重复处理规则不一样
     * @param accountFileDO
     */
    private void processFileNameDuplicate(AccountFileDO accountFileDO) {

        Long selectCount = accountFileMapper.selectCount(new QueryWrapper<AccountFileDO>()
                .eq("account_id", accountFileDO.getAccountId())
                .eq("parent_id", accountFileDO.getParentId())
                .eq("is_dir", accountFileDO.getIsDir())
                .eq("file_name", accountFileDO.getFileName()));

        if(selectCount>0){
            //处理重复文件夹
            if(Objects.equals(accountFileDO.getIsDir(), FolderFlagEnum.YES.getCode())){
                accountFileDO.setFileName(accountFileDO.getFileName()+"_"+System.currentTimeMillis());
            }else {
                //处理重复文件名,提取文件拓展名
                String[] split = accountFileDO.getFileName().split("\\.");
                accountFileDO.setFileName(split[0]+"_"+System.currentTimeMillis()+"."+split[1]);
            }
        }


    }

    /**
     * 检查父文件是否存在
     * @param accountFileDTO
     */
    private void checkParentFileId(AccountFileDTO accountFileDTO) {
        if(accountFileDTO.getParentId()!=0){
            AccountFileDO accountFileDO = accountFileMapper.selectOne(
                    new QueryWrapper<AccountFileDO>()
                            .eq("id", accountFileDTO.getParentId())
                            .eq("account_id", accountFileDTO.getAccountId()));

            if(accountFileDO == null){
                throw new BizException(BizCodeEnum.FILE_NOT_EXISTS);
            }
        }

    }
}
