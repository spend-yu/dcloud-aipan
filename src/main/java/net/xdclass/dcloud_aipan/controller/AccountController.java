package net.xdclass.dcloud_aipan.controller;


import io.minio.credentials.Jwt;
import net.xdclass.dcloud_aipan.controller.req.AccountLoginReq;
import net.xdclass.dcloud_aipan.controller.req.AccountRegisterReq;
import net.xdclass.dcloud_aipan.dto.AccountDTO;
import net.xdclass.dcloud_aipan.enums.BizCodeEnum;
import net.xdclass.dcloud_aipan.interceptor.LoginInterceptor;
import net.xdclass.dcloud_aipan.service.AccountService;
import net.xdclass.dcloud_aipan.until.JsonData;
import net.xdclass.dcloud_aipan.until.JwtUtil;
import org.apache.tomcat.Jar;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/account/v1")
public class AccountController {

    @Autowired
    private AccountService accountService;

    /**
     *  注册
     * @return
     */
    @PostMapping("register")
    public JsonData register(@RequestBody AccountRegisterReq req){

        accountService.register(req);
        return JsonData.buildSuccess();
    }

    /**
     * 头像上传接口
     */
    @PostMapping("upload_avatar")
    public JsonData uploadAvatar(@RequestParam MultipartFile file){

        String url = accountService.uploadAvatar(file);

        return JsonData.buildSuccess();
    }

    @PostMapping("login")
    public JsonData login(@RequestParam AccountLoginReq req){

        AccountDTO accountDTO = accountService.login(req);

        //生成token jwt 一般前端存储在localStorage里，或sessionStorage里
        String token = JwtUtil.geneLoginJWT(accountDTO);


        return JsonData.buildSuccess(token);
    }

    /**
     * 获取用户详情
     * @return
     */
    @GetMapping("detail")
    public JsonData detail(){
        AccountDTO accountDTO = accountService.queryDetail(LoginInterceptor.threadLocal.get().getId());
        return JsonData.buildSuccess(accountDTO);
    }

}
