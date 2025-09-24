package com.danyc;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.danyc.dto.resp.GalaxyIptvResp;
import com.danyc.util.http.HttpRequest;
import com.danyc.util.http.HttpResponse;
import com.danyc.util.lang.CollectionUtil;
import com.danyc.util.lang.StrUtil;
import com.google.common.collect.Maps;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * <p></p>
 * <p>2025-09-23 15:20</p>
 *
 * @author Dan
 **/
@Slf4j
public class JsUnicomIptvApplication {

    /**
     * 银河互联网电视 IPTV 数据源
     */
    private static final String IPTV_DATA_SOURCE_URL = "http://live.epg.gitv.tv/tagNewestEpgList/JS_CUCC/1/100/0.json";
    private static final String SUCCESS = "A000000";
    private static final String CCTV = "CCTV";
    private static final Pattern PATTERN = Pattern.compile("高清|超清|-8M|-|财经频道");
    /**
     * 匹配数字
     */
    private static final Pattern DIGITAL = Pattern.compile("\\d");
    private static final Map<String, List<String>> GROUP_MAP = Maps.newLinkedHashMapWithExpectedSize(10);
    private static JSONObject EPG_CONFIG = new JSONObject();

    static {
        GROUP_MAP.put("CCTV", Arrays.asList("CCTV", "CGTN"));
        GROUP_MAP.put("少儿", Arrays.asList("少儿", "卡通", "CCTV-14", "南京少儿"));
        GROUP_MAP.put("卫视", List.of("卫视", "江苏", "南京"));
        GROUP_MAP.put("教育", Arrays.asList("CETV", "教育"));

        // 读取 EPG 配置文件
        Optional.ofNullable(JsUnicomIptvApplication.class.getClassLoader().getResource("epg.json")).ifPresent(resource -> {
            try {
                String epgConfig = Files.readString(new File(resource.getPath()).toPath());
                if (StringUtils.isNotBlank(epgConfig)) {
                    EPG_CONFIG = JSON.parseObject(epgConfig);
                }
            } catch (Exception ignored) {
            }
        });
    }

    public static void main(String[] args) {
        List<GalaxyIptvResp> iptv = readData();
        analysisJsUnicomIptv(iptv);
        copyEpgFile();
    }

    /**
     * 解析原始数据源
     *
     * @param iptvRespList 源数据
     */
    private static void analysisJsUnicomIptv(List<GalaxyIptvResp> iptvRespList) {
        List<GalaxyIptvResp> filter = filterChannelsStream(iptvRespList);
        // 根据频道名称分组
        Map<String, List<GalaxyIptvResp>> groupMap = filter.stream()
                .collect(Collectors.groupingBy(condition -> matchGroup(condition.getChnName())));
        // 创建临时目录
        createSubDirectory("iptv");
        try (OutputStream outputStream = Files.newOutputStream(Paths.get("iptv/js-unicom-iptv.m3u"));
             OutputStreamWriter streamWriter = new OutputStreamWriter(outputStream, StandardCharsets.UTF_8);
             BufferedWriter buffer = new BufferedWriter(streamWriter)) {
            buffer.write("#EXTM3U");
            buffer.newLine();

            for (String groupName : GROUP_MAP.keySet()) {
                writeFile(buffer, groupName, groupMap);
            }

            // 最后一个默认分组
            writeFile(buffer, "其他", groupMap);

            // 获取自定义文件
            Optional.ofNullable(JsUnicomIptvApplication.class.getClassLoader().getResource("custom"))
                    .flatMap(resource -> Optional.ofNullable(new File(resource.getPath()).listFiles()))
                    .ifPresent(files -> {
                        for (File file : files) {
                            try {
                                buffer.write(Files.readString(file.toPath()));
                            } catch (Exception e) {
                                log.error("读取文件{}出现异常：{}", file.getAbsoluteFile(), e.getMessage(), e);
                            }
                        }
                    });
        } catch (Exception e) {
            log.error("写入文件出现异常：{}", e.getMessage(), e);
        }
    }

    /**
     * 写入文件
     *
     * @param buffer    文件写入对象
     * @param groupName 分组名称
     * @param groupMap  分组数据
     */
    private static void writeFile(BufferedWriter buffer, String groupName,
                                  Map<String, List<GalaxyIptvResp>> groupMap) {
        List<GalaxyIptvResp> groupIptv = groupMap.get(groupName);
        if (CollectionUtil.isEmpty(groupIptv)) {
            return;
        }

        if (groupName.equals(CCTV)) {
            // 处理cctv的顺序
            groupIptv.forEach(item -> {
                String num = extractNumbers(item.getChnName());
                if (StringUtils.isNotBlank(num)) {
                    item.setChnNum(Integer.valueOf(num));
                }
                if (item.getChnNum() == null) {
                    item.setChnNum(Integer.MAX_VALUE);
                }
            });
            groupIptv.sort(Comparator.comparingInt(GalaxyIptvResp::getChnNum));
        } else {
            groupIptv.sort(Comparator.comparing(GalaxyIptvResp::getChnName));
        }

        // 按照频道顺序排序
        for (GalaxyIptvResp iptv : groupIptv) {
            String url = getPlayUrl(iptv.getPlayUrl());
            if (StringUtils.isBlank(url)) {
                // 未能正确获取到播放地址时，跳出当前循环
                continue;
            }

            try {
                String chnName = cleanString(iptv.getChnName());
                String logo = EPG_CONFIG.getString(chnName);

                Map<String, String> metaContent = Maps.newHashMapWithExpectedSize(10);
                metaContent.put("groupName", groupName);
                metaContent.put("tvgName", iptv.getChnName());
                metaContent.put("chnName", chnName);

                // 元数据
                String metaTemplate = "#EXTINF:-1 group-title=\"#{groupName}\" tvg-name=\"#{tvgName}\",#{chnName}";

                // 频道图标非空的
                if (StringUtils.isNotBlank(logo)) {
                    metaContent.put("logo", logo);
                    metaTemplate = "#EXTINF:-1 group-title=\"#{groupName}\" tvg-logo=\"#{logo}\" tvg-name=\"#{tvgName}\",#{chnName}";
                }

                buffer.write(StrUtil.format(metaTemplate, metaContent, false));
                buffer.newLine();
                buffer.write(url);
                buffer.newLine();
            } catch (Exception e) {
                log.error("写入文件出现异常：{}", e.getMessage(), e);
            }
        }
    }

    /**
     * 获取最终的播放地址
     *
     * @param playUrl 播放地址
     * @return m3u播放地址
     */
    private static String getPlayUrl(String playUrl) {
        try (HttpResponse response = HttpRequest.get(playUrl)
                .execute()) {
            String body = response.body();
            if (response.isOk() && StringUtils.isNotBlank(body)) {
                JSONObject data = JSONObject.parseObject(body);
                // 获取播放地址
                String url = data.getString("u");
                if (StringUtils.isNotBlank(url)) {
                    return url;
                }
                log.error("获取播放地址响应失败，原始请求：{}, 请求响应：{}", playUrl, response);
            } else {
                log.error("获取播放地址失败，原始请求：{}, 状态码：{}, 请求响应：{}", playUrl, response.getCode(), response);
            }
        } catch (IOException e) {
            log.error("请求异常：{}", e.getMessage(), e);
        }
        return StringUtils.EMPTY;
    }

    /**
     * 读取原始数据源
     */
    private static List<GalaxyIptvResp> readData() {
        try (HttpResponse response = HttpRequest.get(IPTV_DATA_SOURCE_URL)
                .execute()) {
            String body = response.body();
            if (response.isOk() && StringUtils.isNotBlank(body)) {
                JSONObject data = JSONObject.parseObject(body);
                // 响应的状态码
                String code = data.getString("code");
                if (!SUCCESS.equals(code)) {
                    log.error("接口响应失败，请求响应：{}", response);
                }
                return data.getJSONArray("data").toList(GalaxyIptvResp.class);
            } else {
                log.error("iptv数据请求失败，状态码：{}, 请求响应：{}", response.getCode(), response);
            }
        } catch (IOException e) {
            log.error("请求异常：{}", e.getMessage(), e);
        }
        return Collections.emptyList();
    }

    /**
     * 清洗字符串
     *
     * @param input 字符串
     * @return 清洗后的字符串
     */
    private static String cleanString(String input) {
        if (input == null) {
            return StringUtils.EMPTY;
        }

        Matcher matcher = PATTERN.matcher(input);
        return matcher.replaceAll(StringUtils.EMPTY);
    }

    /**
     * 提取出所有数字
     *
     * @param text 文本
     * @return 数字
     */
    private static String extractNumbers(String text) {
        if (text == null) {
            return StringUtils.EMPTY;
        }

        StringBuilder numbers = new StringBuilder();
        Matcher matcher = DIGITAL.matcher(text);
        while (matcher.find()) {
            numbers.append(matcher.group());
        }
        return numbers.toString();
    }

    /**
     * 创建子目录
     *
     * @param dirName 目录名称
     */
    private static void createSubDirectory(String dirName) {
        File subDir = new File(dirName);
        if (!subDir.exists()) {
            if (!subDir.mkdir()) {
                log.error("目录{}创建失败", dirName);
            }
        }
    }

    /**
     * 复制epg文件
     */
    private static void copyEpgFile() {
        createSubDirectory("iptv/epg");
        Path target = Paths.get("iptv/epg");
        // 获取epg文件
        Optional.ofNullable(JsUnicomIptvApplication.class.getClassLoader().getResource("epg"))
                .flatMap(resource -> Optional.ofNullable(new File(resource.getPath()).listFiles()))
                .ifPresent(files -> {
                    for (File file : files) {
                        Path source = file.toPath();
                        try {
                            Files.copy(file.toPath(), target.resolve(source.getFileName()));
                        } catch (Exception ignored) {
                        }
                    }
                });
    }

    /**
     * 根据频道名称分组，按照清晰度等级分级，取出最高清晰度的
     *
     * @param channels iptv数据
     * @return 频道列表
     */
    private static List<GalaxyIptvResp> filterChannelsStream(List<GalaxyIptvResp> channels) {
        return new ArrayList<>(channels.stream()
                .collect(Collectors.toMap(iptv -> cleanString(iptv.getChnName()), Function.identity(),
                        BinaryOperator.maxBy(Comparator.comparingInt(GalaxyIptvResp::getQualityLevel))))
                .values());
    }

    /**
     * 根据频道名称匹配分组名称
     *
     * @param channelName 频道名称
     * @return 分组名称
     */
    private static String matchGroup(String channelName) {
        // 存储匹配结果和优先级
        Map<String, Integer> matches = Maps.newHashMapWithExpectedSize(50);

        for (Map.Entry<String, List<String>> entry : GROUP_MAP.entrySet()) {
            String groupName = entry.getKey();
            List<String> keywords = entry.getValue();

            for (String keyword : keywords) {
                if (channelName.contains(keyword)) {
                    // 使用关键词长度作为优先级，越长越具体
                    matches.put(groupName, Math.max(
                            matches.getOrDefault(groupName, 0),
                            keyword.length()
                    ));
                }
            }
        }

        if (matches.isEmpty()) {
            return "其他";
        }

        // 返回优先级最高的匹配
        return matches.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse("其他");
    }
}
