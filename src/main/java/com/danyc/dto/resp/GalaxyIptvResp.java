package com.danyc.dto.resp;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * <p>银河互联网电视 IPTV 数据源请求响应结果</p>
 * <p>2025-09-23 16:22</p>
 *
 * @author Dan
 **/
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GalaxyIptvResp {

    /**
     * 播放地址
     */
    private String playUrl;

    /**
     * 标签
     */
    private String tag;

    /**
     * 频道代码：guangdongjiajiakatong
     */
    private String chnunCode;

    /**
     * 频道代码：G_JIAJIA
     */
    private String chnCode;

    /**
     * 频道名称
     */
    private String chnName;

    /**
     * 频道顺序
     */
    private Integer chnNum;

    /**
     * 获取清晰度等级
     *
     * @return 清晰度等级
     */
    public int getQualityLevel() {
        final String hq = "HQ";
        final String hd = "HD";
        final String cq = "CQ";

        // 高清
        final String high = "高清";
        // 超清
        final String ultra = "超清";

        // 级别
        int level = 0;

        if (chnCode != null && chnCode.toUpperCase().contains(hq)) {
            level = 3;
        }

        if (chnCode != null && chnCode.toUpperCase().contains(hd)) {
            level = 2;
        }

        if (chnCode != null && chnCode.toUpperCase().contains(cq)) {
            level = 1;
        }

        // 频道名称包含超清、高清的优先级更高
        if (chnName.contains(ultra)) {
            level += 3;
        }

        if (chnName.contains(high)) {
            level += 2;
        }

        if (chnNum != null) {
            level += 1;
        }

        return level;
    }
}
