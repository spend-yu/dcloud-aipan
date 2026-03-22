//package net.xdclass.dcloud_aipan.controller;
//
//import io.minio.MinioClient;
//import io.minio.PutObjectArgs;
//import net.xdclass.dcloud_aipan.config.MinioConfig;
//import net.xdclass.dcloud_aipan.until.CommonUtil;
//import net.xdclass.dcloud_aipan.until.JsonData;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.web.bind.annotation.*;
//import org.springframework.web.multipart.MultipartFile;
//
//import java.io.InputStream;
//
//@RestController
//@RequestMapping("/api/test/v1")
//public class TestController {
//
//    @Autowired
//    private MinioConfig minioConfig;
//
////    @Autowired
////    private MinioClient minioClient;
//
//    @PostMapping("upload")
//    public JsonData testUpload(@RequestParam("file")MultipartFile file){
//
//        String filename = CommonUtil.getFilePath(file.getOriginalFilename());
//
//        try{
//
//            InputStream inputStream = file.getInputStream();
//
////            minioClient.putObject(PutObjectArgs.builder().bucket(minioConfig.getBucketName())
////                    .object(filename)
////                    .stream(inputStream,inputStream.available(),-1).build());
//
//        }catch (Exception e){
//            e.printStackTrace();
//        }
//
//        String url = minioConfig.getEndpoint() + "/" + minioConfig.getBucketName() + "/" + filename;
//        return JsonData.buildSuccess(url);
//
//    }
//}
