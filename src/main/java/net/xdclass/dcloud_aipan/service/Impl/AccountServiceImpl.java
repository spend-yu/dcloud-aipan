package net.xdclass.dcloud_aipan.service.Impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import net.xdclass.dcloud_aipan.component.StoreEngine;
import net.xdclass.dcloud_aipan.config.AccountConfig;
import net.xdclass.dcloud_aipan.config.MinioConfig;
import net.xdclass.dcloud_aipan.controller.req.AccountLoginReq;
import net.xdclass.dcloud_aipan.controller.req.AccountRegisterReq;
import net.xdclass.dcloud_aipan.controller.req.FolderCreateReq;
import net.xdclass.dcloud_aipan.dto.AccountDTO;
import net.xdclass.dcloud_aipan.dto.StorageDTO;
import net.xdclass.dcloud_aipan.enums.AccountRoleEnum;
import net.xdclass.dcloud_aipan.enums.BizCodeEnum;
import net.xdclass.dcloud_aipan.exception.BizException;
import net.xdclass.dcloud_aipan.mapper.AccountFileMapper;
import net.xdclass.dcloud_aipan.mapper.AccountMapper;
import net.xdclass.dcloud_aipan.mapper.StorageMapper;
import net.xdclass.dcloud_aipan.model.AccountDO;
import net.xdclass.dcloud_aipan.model.AccountFileDO;
import net.xdclass.dcloud_aipan.model.StorageDO;
import net.xdclass.dcloud_aipan.service.AccountFileService;
import net.xdclass.dcloud_aipan.service.AccountService;
import net.xdclass.dcloud_aipan.until.CommonUtil;
import net.xdclass.dcloud_aipan.until.JsonData;
import net.xdclass.dcloud_aipan.until.SpringBeanUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.DigestUtils;
import org.springframework.validation.BindException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Service
@Slf4j
public class AccountServiceImpl implements AccountService {

    @Autowired
    private AccountMapper accountMapper;

    @Autowired
    private StoreEngine filestoreEngine;

    @Autowired
    private MinioConfig minioConfig;

    @Autowired
    private StorageMapper storageMapper;

    @Autowired
    private AccountFileService accountFileService;
    @Autowired
    private AccountFileMapper accountFileMapper;

    /**
     * 1.查询手机号是否重复
     * 2.加密密码
     * 3.插入数据库
     * 4.其他相关初始化操作
     * @param req
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void register(AccountRegisterReq req) {

        //1.查询手机号是否重复
        List<AccountDO> accountDOList = accountMapper.selectList(new QueryWrapper<AccountDO>().eq("phone", req.getPhone()));
        if(!accountDOList.isEmpty()){
            throw new BizException(BizCodeEnum.ACCOUNT_REPEAT);
        }

        AccountDO accountDO = SpringBeanUtil.copyProperties(req, AccountDO.class);

        //加密
        String md5Password = DigestUtils.md5DigestAsHex((AccountConfig.ACCOUNT_SALT+req.getPassword()).getBytes());
        accountDO.setPassword(md5Password);
        accountDO.setRole(AccountRoleEnum.COMMON.name());
        accountMapper.insert(accountDO);

        //默认存储空间
        StorageDO storageDO = new StorageDO();
        storageDO.setAccountId(accountDO.getId());
        storageDO.setUsedSize(0L);
        storageDO.setTotalSize(AccountConfig.DEFAULT_BUCKET_SIZE);
        storageMapper.insert(storageDO);

        //初始化根目录
        FolderCreateReq creatRootFolderReq = FolderCreateReq.builder()
                .accountId(accountDO.getId())
                .folderName(AccountConfig.ROOT_FOLDER_NAME)
                .parentId(AccountConfig.ROOT_PARENT_ID)
                .build();

        accountFileService.createFolder(creatRootFolderReq);



    }

    @Override
    public String uploadAvatar(MultipartFile file) {

        String filename = CommonUtil.getFilePath(file.getOriginalFilename());
        filestoreEngine.upload(minioConfig.getAvatarBucketName(),filename,file);

        return minioConfig.getEndpoint() + "/" + minioConfig.getAvatarBucketName() + "/" + filename;
    }

    @Override
    public AccountDTO login(AccountLoginReq req) {

        //处理密码
        String md5Password = DigestUtils.md5DigestAsHex((AccountConfig.ACCOUNT_SALT+req.getPassword()).getBytes());

        AccountDO accountDO = accountMapper.selectOne(new QueryWrapper<AccountDO>().eq("phone", req.getPhone()).eq("password", md5Password));

        if(accountDO == null){
            throw new BizException(BizCodeEnum.ACCOUNT_PWD_ERROR);
        }

        return SpringBeanUtil.copyProperties(accountDO, AccountDTO.class);

    }

    @Override
    public AccountDTO queryDetail(Long id) {
        //账号详情
        AccountDO accountDO = accountMapper.selectById(id);
        AccountDTO accountDTO =  SpringBeanUtil.copyProperties(accountDO, AccountDTO.class);

        //获取存储信息
        StorageDO storageDO = storageMapper.selectOne(new QueryWrapper<StorageDO>().eq("account_id", id));
        accountDTO.setStorageDTO(SpringBeanUtil.copyProperties(storageDO, StorageDTO.class));

        //获取文件信息
        AccountFileDO accountFileDO = accountFileMapper.selectOne(new QueryWrapper<AccountFileDO>().eq("account_id", id)
                .eq("parent_id", AccountConfig.ROOT_PARENT_ID));
        accountDTO.setRootFileId(accountFileDO.getId());
        accountDTO.setRootFileName(accountFileDO.getFileName());

        return accountDTO;
    }
}
