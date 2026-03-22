package net.xdclass.dcloud_aipan.config;

import com.amazonaws.ClientConfiguration;
import com.amazonaws.Protocol;
import com.amazonaws.auth.AWSCredentials;
import com.amazonaws.auth.AWSStaticCredentialsProvider;
import com.amazonaws.auth.BasicAWSCredentials;
import com.amazonaws.client.builder.AwsClientBuilder;
import com.amazonaws.regions.Regions;
import com.amazonaws.services.s3.AmazonS3;
import com.amazonaws.services.s3.AmazonS3Client;
import com.amazonaws.services.s3.AmazonS3ClientBuilder;
import jakarta.annotation.Resource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AmazonS3Config {

    /**
     * minio 配置类
     */
    @Resource
    private MinioConfig minioConfig;


    /**
     * 创建并配置s3 客户端
     * @return
     */
    @Bean(name = "amazonS3Clent")
    public AmazonS3Client getClient(){

        //创建客户端配置
        ClientConfiguration config = new ClientConfiguration();

        //配置协议
        config.setProtocol(Protocol.HTTP);

        //配置超时时间
        config.setConnectionTimeout(5000);
        config.setUseExpectContinue(true);

        //使用minio配置的密钥创建访问凭证
        AWSCredentials awsCredentials = new BasicAWSCredentials(
                minioConfig.getAccessKey(),
                minioConfig.getAccessSecret()
        );


        //设置Endponit
        AwsClientBuilder.EndpointConfiguration endpointConfiguration = new AwsClientBuilder.EndpointConfiguration(
                minioConfig.getEndpoint(),
                Regions.US_EAST_1.name()
        );

        //使用以上配置并返回S3客户端
        return (AmazonS3Client) AmazonS3ClientBuilder.standard()
                .withClientConfiguration(config)
                .withCredentials(new AWSStaticCredentialsProvider(awsCredentials))
                .withEndpointConfiguration(endpointConfiguration)
                .withPathStyleAccessEnabled(true).build();

    }
}
