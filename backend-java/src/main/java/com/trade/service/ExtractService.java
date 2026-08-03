package com.trade.service;

import com.trade.dto.ExtractResult;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 智能提取服务：用正则表达式从用户自由文本中提取 类别/价格/成色/关键词。
 * <p>
 * 类别共 5 类：数码电子 / 教材书籍 / 生活用品 / 运动户外 / 服饰箱包，
 * 采用"关键词命中计数 + 顺序决胜"的打分策略；价格与成色用正则提取。
 */
@Service
public class ExtractService {

    /** 五类商品的关键词映射（命中越多得分越高） */
    private static final Map<String, List<String>> CATEGORY_KEYWORDS = new LinkedHashMap<>();

    /** 类别优先级顺序（并列得分时靠前者胜出） */
    private static final List<String> CATEGORY_ORDER = List.of(
            "数码电子", "教材书籍", "生活用品", "服饰箱包", "运动户外");

    /** 成色关键词（长词在前，避免"全新"误匹配"九成新"等） */
    private static final List<String> CONDITIONS = List.of(
            "九五新", "九成新", "八成新", "七成新", "六成新", "五成新", "全新");

    /** 价格正则一：带货币单位（350块 / 350元 / ¥350） */
    private static final Pattern PRICE_WITH_UNIT =
            Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*(?:元|块钱|块|rmb|RMB|￥|¥)");

    /** 价格正则二：独立数字兜底（需排除"10.1寸""32G"等误匹配） */
    private static final Pattern PRICE_STANDALONE =
            Pattern.compile("(?<![\\d.])(\\d+(?:\\.\\d+)?)(?![\\d.])(?!\\s*[Gg寸英寸])");

    /** 关键词窗口长度：命中词前后各截取若干字符形成"商品关键词" */
    private static final int KEYWORD_BEFORE = 3;
    private static final int KEYWORD_AFTER = 2;

    static {
        CATEGORY_KEYWORDS.put("数码电子",
                List.of("平板", "pad", "手机", "电话", "耳机", "耳塞", "电脑", "笔记本", "硬盘", "摄像头",
                        "散热器", "手写笔", "数据线", "快充", "充电", "手环", "读卡器", "音箱", "蓝牙",
                        "键盘", "鼠标", "显示器", "相机", "手表", "电子", "智能", "kindle", "阅读器"));
        CATEGORY_KEYWORDS.put("教材书籍",
                List.of("教材", "课本", "教程", "真题", "试卷", "习题", "笔记", "考研", "英语", "六级",
                        "数学", "物理", "化学", "会计", "经济", "政治", "词典", "图书", "小说", "书"));
        CATEGORY_KEYWORDS.put("生活用品",
                List.of("桌子", "小桌子", "暖手宝", "除湿", "洗衣液", "插线板", "鞋架", "垃圾桶", "保温杯",
                        "蚊帐", "台灯", "衣架", "收纳", "水杯", "毛巾", "枕头", "被子", "拖把", "置物架", "挂钩",
                        "洗衣机", "风扇", "空调", "冰箱"));
        CATEGORY_KEYWORDS.put("服饰箱包",
                List.of("T恤", "恤", "短裤", "长裤", "裤", "鞋", "帽", "羊毛衫", "毛衣", "皮带", "钱包",
                        "袜", "风衣", "手套", "衣服", "服饰", "外套", "卫衣", "衬衫", "裙", "围巾", "箱包",
                        "棉服", "棉衣", "羽绒服", "大衣", "背心"));
        CATEGORY_KEYWORDS.put("运动户外",
                List.of("自行车", "单车", "山地车", "球拍", "乒乓球", "篮球", "足球", "羽毛球", "滑板",
                        "护腕", "拉力器", "飞盘", "登山", "背包", "瑜伽", "跑步", "腰包", "毽子", "健身",
                        "运动", "跳绳", "哑铃", "帐篷", "露营", "骑行"));
    }

    /**
     * 从自由文本中提取 类别/价格/成色/关键词，返回完整 ExtractResult。
     */
    public ExtractResult extract(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("待提取文本不能为空");
        }
        ExtractResult result = new ExtractResult();
        result.setCategory(extractCategory(text));
        result.setPrice(extractPrice(text));
        result.setItemCondition(extractCondition(text));
        result.setKeywords(extractKeywords(text));
        return result;
    }

    /** 提取类别：统计各类别关键词命中数，取最高分（并列时按 CATEGORY_ORDER 顺序） */
    public String extractCategory(String text) {
        Map<String, Integer> scores = new LinkedHashMap<>();
        for (String cat : CATEGORY_ORDER) {
            scores.put(cat, 0);
        }
        for (Map.Entry<String, List<String>> e : CATEGORY_KEYWORDS.entrySet()) {
            int score = 0;
            for (String kw : e.getValue()) {
                if (text.contains(kw)) {
                    score++;
                }
            }
            scores.put(e.getKey(), score);
        }
        String best = null;
        int bestScore = 0;
        for (String cat : CATEGORY_ORDER) {
            int s = scores.get(cat);
            if (s > bestScore) {
                bestScore = s;
                best = cat;
            }
        }
        return best;
    }

    /** 提取价格：优先带单位匹配，其次独立数字（范围 20~100000，避开尺寸/容量） */
    public BigDecimal extractPrice(String text) {
        Matcher unit = PRICE_WITH_UNIT.matcher(text);
        if (unit.find()) {
            return new BigDecimal(unit.group(1));
        }
        Matcher standalone = PRICE_STANDALONE.matcher(text);
        while (standalone.find()) {
            BigDecimal v = new BigDecimal(standalone.group(1));
            if (v.compareTo(new BigDecimal("20")) >= 0 && v.compareTo(new BigDecimal("100000")) <= 0) {
                return v;
            }
        }
        return null;
    }

    /** 提取成色：命中第一个成色关键词 */
    public String extractCondition(String text) {
        for (String c : CONDITIONS) {
            if (text.contains(c)) {
                return c;
            }
        }
        return null;
    }

    /**
     * 提取关键词：遍历文本中出现的类别关键词，取其前后各截取一小段
     * 形成"商品关键词"（如"平板" -> "安卓平板"），按出现顺序去重返回。
     */
    public List<String> extractKeywords(String text) {
        List<String> result = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        // 记录每个关键词首次出现位置，用于排序
        List<int[]> hits = new ArrayList<>(); // {start, end}
        for (List<String> kws : CATEGORY_KEYWORDS.values()) {
            for (String kw : kws) {
                int idx = text.indexOf(kw);
                if (idx >= 0) {
                    hits.add(new int[]{idx, idx + kw.length()});
                }
            }
        }
        hits.sort((a, b) -> Integer.compare(a[0], b[0]));
        for (int[] h : hits) {
            int start = Math.max(0, h[0] - KEYWORD_BEFORE);
            int end = Math.min(text.length(), h[1] + KEYWORD_AFTER);
            String phrase = text.substring(start, end);
            if (seen.add(phrase)) {
                result.add(phrase);
            }
            if (result.size() >= 5) {
                break;
            }
        }
        return result;
    }
}
