package com.trade.util;

import jakarta.annotation.PostConstruct;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

/**
 * 同义词加载器：加载 classpath 下的 synonym.properties，
 * 构建"关键词 -> 同义词组"的双向映射，供 SearchService 做查询扩展。
 * <p>
 * 例如：自行车=单车,山地车
 * 搜索"自行车"时扩展为 [自行车, 单车, 山地车]；搜索"单车"时同样能反向命中"自行车"。
 */
@Component
public class SynonymLoader {

    /** 同义词配置文件路径（classpath 根目录） */
    private static final String PROPERTIES_PATH = "synonym.properties";

    /**
     * 同义词映射表：词 -> 与该词等价的全部写法（含自身）。
     * 双向构建：正向（关键词 -> 同义词）与反向（同义词 -> 关键词）合并。
     */
    private final Map<String, List<String>> synonymMap = new LinkedHashMap<>();

    /**
     * 初始化：读取 properties 并构建双向映射。
     * 注意：Properties.load(InputStream) 默认按 ISO-8859-1 读取，
     * 为支持中文必须改用 UTF-8 的 Reader 加载。
     */
    @PostConstruct
    public void init() {
        Properties props = new Properties();
        try (InputStream in = new ClassPathResource(PROPERTIES_PATH).getInputStream();
             Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            props.load(reader);
        } catch (Exception e) {
            throw new IllegalStateException("加载同义词配置文件失败: " + PROPERTIES_PATH, e);
        }

        // 第一遍：收集全部词条（正向）
        Map<String, List<String>> forward = new LinkedHashMap<>();
        for (String key : props.stringPropertyNames()) {
            List<String> values = new ArrayList<>();
            for (String v : props.getProperty(key).split("[,，]")) {
                v = v.trim();
                if (!v.isEmpty() && !v.equals(key)) {
                    values.add(v);
                }
            }
            forward.put(key, values);
        }
        // 第二遍：构建双向映射（正向 + 反向 + 交叉合并）
        for (Map.Entry<String, List<String>> e : forward.entrySet()) {
            String key = e.getKey();
            List<String> values = e.getValue();
            // 正向：key -> [key, 同义词...]
            Set<String> group = new LinkedHashSet<>();
            group.add(key);
            group.addAll(values);
            // 反向：每个同义词 -> 同组全部词
            for (String v : values) {
                Set<String> reverse = new LinkedHashSet<>();
                reverse.add(v);
                reverse.addAll(group);
                synonymMap.put(v, Collections.unmodifiableList(new ArrayList<>(reverse)));
            }
            synonymMap.put(key, Collections.unmodifiableList(new ArrayList<>(group)));
        }
    }

    /**
     * 关键词扩展：返回该词及其全部等价写法（含自身、同义词、反向词）。
     *
     * @param keyword 原始关键词
     * @return 扩展后的词集合（含原始词本身）
     */
    public List<String> expand(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return Collections.emptyList();
        }
        String k = keyword.trim();
        List<String> expanded = synonymMap.get(k);
        return expanded != null ? expanded : Collections.singletonList(k);
    }
}
