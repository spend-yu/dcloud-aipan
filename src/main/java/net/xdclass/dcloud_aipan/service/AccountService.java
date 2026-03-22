package net.xdclass.dcloud_aipan.service;

import net.xdclass.dcloud_aipan.controller.req.AccountRegisterReq;

public interface AccountService {
    /**
     *  注册
     * @param req
     */
    void register(AccountRegisterReq req);
}
