package net.xdclass.dcloud_aipan;

import cn.hutool.core.date.DateUtil;
import com.amazonaws.HttpMethod;
import com.amazonaws.services.s3.AmazonS3Client;
import com.amazonaws.services.s3.model.GeneratePresignedUrlRequest;
import com.amazonaws.services.s3.model.ObjectMetadata;
import com.amazonaws.services.s3.model.PutObjectResult;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import net.xdclass.dcloud_aipan.config.AmazonS3Config;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.io.FileInputStream;
import java.net.URL;
import java.util.Date;

@SpringBootTest
@Slf4j
public class AmazonS3ClientTests {

    @Autowired
    private AmazonS3Client amazonS3Client;

    //============bucket

    /**
     * 判断bucket是否存在
     */
    @Test
    public void bucketExists() {
        boolean bucketExist = amazonS3Client.doesBucketExist("ai-pan");
        log.info("bucket是否存在:{}", bucketExist);
    }


    /**
     * 上传单个文件，直接写入文本
     */
    @Test
    public void putObject() {
        PutObjectResult putObject = amazonS3Client.putObject("ai-pan", "test.txt", "hello world");
        log.info("putObject:{}",putObject);
    }


    /**
     * 上传文件，输入流的方式，带上文件元数据
     */
    @Test
    @SneakyThrows
    public void testUploadFileByInputStream() {

        try(FileInputStream inputStream = new FileInputStream("D:\\Yuanbao\\aaaaa.jpg")){
            ObjectMetadata objectMetadata = new ObjectMetadata();
            objectMetadata.setContentType("image/jpg");
            PutObjectResult putObject = amazonS3Client.putObject("ai-pan","/aa/aaaaa.jpg", inputStream, objectMetadata);
            log.info("putObject:{}",putObject);

        }

    }


    /**
     * 生成访问地址
     */
    @Test
    public void testGeneratePresignedUrl() {
        // 预签名url过期时间(ms)
        long PRE_SIGN_URL_EXPIRE = 60 * 10 * 1000L;
        // 计算预签名url的过期日期
        Date expireDate = DateUtil.offsetMillisecond(new Date(), (int) PRE_SIGN_URL_EXPIRE);
        // 创建生成预签名url的请求，并设置过期时间和HTTP方法, withMethod是生成的URL访问方式,是权限控制的一种方式
        GeneratePresignedUrlRequest request = new GeneratePresignedUrlRequest("ai-pan", "aa/aaaaa.jpg")
                .withExpiration(expireDate).withMethod(HttpMethod.GET);


        // 生成预签名url
        URL preSignedUrl = amazonS3Client.generatePresignedUrl(request);

        // 输出预签名url
        System.out.println(preSignedUrl.toString());
    }

}
