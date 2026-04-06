package net.xdclass.dcloud_aipan.component;

import com.amazonaws.HttpMethod;
import com.amazonaws.services.s3.AmazonS3Client;
import com.amazonaws.services.s3.model.*;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletResponse;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.apache.tomcat.util.http.fileupload.IOUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.InputStream;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * MinIO 文件存储引擎实现
 * 基于 Amazon S3 协议的文件存储组件，提供桶管理、文件上传下载等功能
 *
 * @author xdclass
 * @version 1.0
 */
@Component
@Slf4j
public class MinioFileStoreEngine implements StoreEngine {

    /** 下载文件时的内容类型 */
    private static final String DOWNLOAD_CONTENT_TYPE = "application/octet-stream";
    
    /** 下载文件时的强制下载前缀 */
    private static final String CONTENT_DISPOSITION_PREFIX = "attachment;filename=";

    @Resource
    private AmazonS3Client amazonS3Client;

    /**
     * 判断桶是否存在
     *
     * @param bucketName 桶名称
     * @return true-桶存在，false-桶不存在
     */
    @Override
    public boolean bucketExists(String bucketName) {
        if (!StringUtils.hasText(bucketName)) {
            log.error("桶名称不能为空");
            return false;
        }
        try {
            return amazonS3Client.doesBucketExistV2(bucketName);
        } catch (Exception e) {
            log.error("检查桶是否存在失败，bucketName: {}", bucketName, e);
            return false;
        }
    }

    /**
     * 删除桶
     *
     * @param bucketName 桶名称
     * @return true-删除成功，false-删除失败或桶不存在
     */
    @Override
    public boolean removeBucket(String bucketName) {
        if (!StringUtils.hasText(bucketName)) {
            log.error("桶名称不能为空");
            return false;
        }
        try {
            if (bucketExists(bucketName)) {
                amazonS3Client.deleteBucket(bucketName);
                log.info("成功删除桶，bucketName: {}", bucketName);
                return true;
            }
            log.warn("桶不存在，无法删除，bucketName: {}", bucketName);
            return false;
        } catch (Exception e) {
            log.error("删除桶失败，bucketName: {}", bucketName, e);
            return false;
        }
    }

    /**
     * 创建桶，如果桶已存在则跳过创建
     *
     * @param bucketName 桶名称
     */
    @Override
    public void createBucket(String bucketName) {
        if (!StringUtils.hasText(bucketName)) {
            log.error("桶名称不能为空");
            return;
        }
        try {
            if (!bucketExists(bucketName)) {
                amazonS3Client.createBucket(bucketName);
                log.info("成功创建桶，bucketName: {}", bucketName);
            } else {
                log.info("桶已存在，跳过创建，bucketName: {}", bucketName);
            }
        } catch (Exception e) {
            log.error("创建桶失败，bucketName: {}", bucketName, e);
        }
    }

    /**
     * 获取所有桶列表
     *
     * @return 桶列表
     */
    @Override
    public List<Bucket> getAllBucket() {
        try {
            return amazonS3Client.listBuckets();
        } catch (Exception e) {
            log.error("获取桶列表失败", e);
            return Collections.emptyList();
        }
    }

    /**
     * 列出指定桶中的所有对象摘要
     *
     * @param bucketName 桶名称
     * @return 对象摘要列表，如果桶不存在或发生错误则返回空列表
     */
    @Override
    public List<S3ObjectSummary> listObjects(String bucketName) {
        if (!StringUtils.hasText(bucketName)) {
            log.error("桶名称不能为空");
            return Collections.emptyList();
        }
        try {
            return amazonS3Client.listObjects(bucketName).getObjectSummaries();
        } catch (Exception e) {
            log.error("列出对象失败，bucketName: {}", bucketName, e);
            return Collections.emptyList();
        }
    }

    /**
     * 判断对象是否存在
     *
     * @param bucketName 桶名称
     * @param objectKey 对象键
     * @return true-对象存在，false-对象不存在或发生错误
     */
    @Override
    public boolean doesObjectExist(String bucketName, String objectKey) {
        if (!StringUtils.hasText(bucketName)) {
            log.error("桶名称不能为空");
            return false;
        }
        if (!StringUtils.hasText(objectKey)) {
            log.error("对象键不能为空");
            return false;
        }
        try {
            return amazonS3Client.doesObjectExist(bucketName, objectKey);
        } catch (Exception e) {
            log.error("检查对象存在失败，bucketName: {}, objectKey: {}", bucketName, objectKey, e);
            return false;
        }
    }

    /**
     * 上传本地文件到指定桶
     *
     * @param bucketName 桶名称
     * @param objectKey 对象键
     * @param localFileName 本地文件路径
     * @return true-上传成功，false-上传失败或桶不存在
     */
    @Override
    public boolean upload(String bucketName, String objectKey, String localFileName) {
        if (!StringUtils.hasText(bucketName)) {
            log.error("桶名称不能为空");
            return false;
        }
        if (!StringUtils.hasText(objectKey)) {
            log.error("对象键不能为空");
            return false;
        }
        if (!StringUtils.hasText(localFileName)) {
            log.error("本地文件名不能为空");
            return false;
        }
        
        try {
            File file = new File(localFileName);
            if (!file.exists()) {
                log.error("文件不存在，localFileName: {}", localFileName);
                return false;
            }
            
            amazonS3Client.putObject(bucketName, objectKey, file);
            log.info("成功上传文件，bucketName: {}, objectKey: {}, fileName: {}", 
                    bucketName, objectKey, localFileName);
            return true;
        } catch (Exception e) {
            log.error("上传文件失败，bucketName: {}, objectKey: {}, localFileName: {}", 
                    bucketName, objectKey, localFileName, e);
            return false;
        }
    }

    /**
     * 上传 MultipartFile 到指定桶
     *
     * @param bucketName 桶名称
     * @param objectKey 对象键
     * @param file 上传的文件
     * @return true-上传成功，false-上传失败或桶不存在
     */
    @Override
    public boolean upload(String bucketName, String objectKey, MultipartFile file) {
        if (!StringUtils.hasText(bucketName)) {
            log.error("桶名称不能为空");
            return false;
        }
        if (!StringUtils.hasText(objectKey)) {
            log.error("对象键不能为空");
            return false;
        }
        if (file == null || file.isEmpty()) {
            log.error("上传的文件不能为空");
            return false;
        }
        
        try (InputStream inputStream = file.getInputStream()) {
            ObjectMetadata objectMetadata = new ObjectMetadata();
            objectMetadata.setContentType(file.getContentType());
            objectMetadata.setContentLength(file.getSize());
            
            amazonS3Client.putObject(bucketName, objectKey, inputStream, objectMetadata);
            log.info("成功上传文件，bucketName: {}, objectKey: {}, fileSize: {}", 
                    bucketName, objectKey, file.getSize());
            return true;
        } catch (Exception e) {
            log.error("上传文件失败，bucketName: {}, objectKey: {}, fileName: {}", 
                    bucketName, objectKey, file.getOriginalFilename(), e);
            return false;
        }
    }

    /**
     * 删除指定桶中的对象
     *
     * @param bucketName 桶名称
     * @param objectKey 对象键
     * @return true-删除成功，false-删除失败或桶不存在
     */
    @Override
    public boolean delete(String bucketName, String objectKey) {
        if (!StringUtils.hasText(bucketName)) {
            log.error("桶名称不能为空");
            return false;
        }
        if (!StringUtils.hasText(objectKey)) {
            log.error("对象键不能为空");
            return false;
        }
        
        try {
            amazonS3Client.deleteObject(bucketName, objectKey);
            log.info("成功删除对象，bucketName: {}, objectKey: {}", bucketName, objectKey);
            return true;
        } catch (Exception e) {
            log.error("删除对象失败，bucketName: {}, objectKey: {}", bucketName, objectKey, e);
            return false;
        }
    }

    /**
     * 生成预签名的下载 URL
     *
     * @param bucketName 桶名称
     * @param objectKey 对象键
     * @param timeout 超时时间
     * @param unit 时间单位
     * @return 预签名 URL，如果生成失败则返回 null
     */
    @Override
    public String getDownloadUrl(String bucketName, String objectKey, long timeout, TimeUnit unit) {
        if (!StringUtils.hasText(bucketName)) {
            log.error("桶名称不能为空");
            return null;
        }
        if (!StringUtils.hasText(objectKey)) {
            log.error("对象键不能为空");
            return null;
        }
        
        try {
            Date expiration = new Date(System.currentTimeMillis() + unit.toMillis(timeout));
            String url = amazonS3Client.generatePresignedUrl(bucketName, objectKey, expiration).toString();
            log.info("生成预签名 URL 成功，bucketName: {}, objectKey: {}, expiration: {}", 
                    bucketName, objectKey, expiration);
            return url;
        } catch (Exception e) {
            log.error("生成预签名 URL 失败，bucketName: {}, objectKey: {}", bucketName, objectKey, e);
            return null;
        }
    }

    /**
     * 下载文件到 HTTP 响应
     *
     * @param bucketName 桶名称
     * @param objectKey 对象键
     * @param response HTTP 响应对象
     */
    @Override
    @SneakyThrows
    public void download2Response(String bucketName, String objectKey, HttpServletResponse response) {
        if (!StringUtils.hasText(bucketName)) {
            log.error("桶名称不能为空");
            return;
        }
        if (!StringUtils.hasText(objectKey)) {
            log.error("对象键不能为空");
            return;
        }
        
        S3Object s3Object = null;
        try {
            s3Object = amazonS3Client.getObject(bucketName, objectKey);
            
            // 提取文件名并进行 URL 编码，防止特殊字符导致的问题
            String fileName = objectKey.substring(objectKey.lastIndexOf("/") + 1);
            String encodedFileName = URLEncoder.encode(fileName, StandardCharsets.UTF_8.name()).replace("+", "%20");
            
            response.setHeader("Content-Disposition", CONTENT_DISPOSITION_PREFIX + encodedFileName);
            response.setContentType(DOWNLOAD_CONTENT_TYPE);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            
            try (InputStream inputStream = s3Object.getObjectContent()) {
                IOUtils.copy(inputStream, response.getOutputStream());
            }
            
            log.info("成功下载文件到响应，bucketName: {}, objectKey: {}", bucketName, objectKey);
        } catch (Exception e) {
            log.error("下载文件失败，bucketName: {}, objectKey: {}", bucketName, objectKey, e);
        } finally {
            // 确保关闭 S3Object 的资源
            if (s3Object != null) {
                try {
                    s3Object.close();
                } catch (Exception e) {
                    log.warn("关闭 S3Object 失败", e);
                }
            }
        }
    }

    @Override
    public PartListing listMultipart(String bucketName, String objectKey, String uploadId) {
        try {
            ListPartsRequest request = new ListPartsRequest(bucketName, objectKey, uploadId);
            return amazonS3Client.listParts(request);
        } catch (Exception e) {
            log.error("errorMsg={}", e);
            return null;
        }
    }

    @Override
    public InitiateMultipartUploadResult initMultipartUploadTask(String bucketName, String objectKey, ObjectMetadata metadata) {
        try {
            InitiateMultipartUploadRequest request = new InitiateMultipartUploadRequest(bucketName, objectKey, metadata);
            return amazonS3Client.initiateMultipartUpload(request);
        } catch (Exception e) {
            log.error("errorMsg={}", e);
            return null;
        }
    }


    @Override
    public URL genePreSignedUrl(String bucketName, String objectKey, HttpMethod httpMethod, Date expiration, Map<String, Object> params) {
        try {
            GeneratePresignedUrlRequest genePreSignedUrlReq =
                    new GeneratePresignedUrlRequest(bucketName, objectKey, httpMethod)
                            .withExpiration(expiration);
            //遍历params作为参数加到genePreSignedUrlReq里面，比如 添加上传ID和分片编号作为请求参数
            //genePreSignedUrlReq.addRequestParameter("uploadId", uploadId);
            //genePreSignedUrlReq.addRequestParameter("partNumber", String.valueOf(i));
            for (Map.Entry<String, Object> entry : params.entrySet()) {
                genePreSignedUrlReq.addRequestParameter(entry.getKey(), String.valueOf(entry.getValue()));
            }
            // 生成并获取预签名URL
            return amazonS3Client.generatePresignedUrl(genePreSignedUrlReq);
        } catch (Exception e) {
            log.error("errorMsg={}", e);
            return null;
        }
    }

    @Override
    public CompleteMultipartUploadResult mergeChunks(String bucketName, String objectKey, String uploadId, List<PartETag> partETags) {
        CompleteMultipartUploadRequest request = new CompleteMultipartUploadRequest(bucketName, objectKey, uploadId, partETags);
        return amazonS3Client.completeMultipartUpload(request);

    }
}
