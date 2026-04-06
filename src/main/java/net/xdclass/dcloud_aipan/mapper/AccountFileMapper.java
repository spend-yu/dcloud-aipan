package net.xdclass.dcloud_aipan.mapper;

import net.xdclass.dcloud_aipan.model.AccountFileDO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import java.util.List;

/**
 * <p>
 * 用户文件表 Mapper 接口
 * </p>
 *
 * @author 小滴课堂-二当家小D,
 * @since 2026-03-22
 */
public interface AccountFileMapper extends BaseMapper<AccountFileDO> {

    void insertFileBatch(List<AccountFileDO> newAccountFileDOList);
}
