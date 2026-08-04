package com.trade.util;

/**
 * 编辑距离工具类：手写经典动态规划（DP）实现 Levenshtein 距离。
 * <p>
 * 用于 SearchService 的模糊匹配：当关键词与商品名/描述包含关系不成立时，
 * 借助编辑距离判断"近似命中"（如输入"耳塞"能匹配"耳塞式耳机"）。
 */
public final class LevenshteinUtil {

    private LevenshteinUtil() {
        // 工具类禁止实例化
    }

    /**
     * 计算两个字符串的编辑距离（插入/删除/替换各计 1 步）。
     *
     * @param a 字符串 a
     * @param b 字符串 b
     * @return 编辑距离（0 表示完全相同）
     */
    public static int distance(String a, String b) {
        if (a == null || b == null) {
            // 任一为空视为完全不等（取另一方的长度）
            return a == null ? (b == null ? 0 : b.length()) : a.length();
        }
        if (a.isEmpty()) {
            return b.length();
        }
        if (b.isEmpty()) {
            return a.length();
        }
        // DP 表格：dp[i][j] 表示 a[0..i-1] 与 b[0..j-1] 的编辑距离
        // 为节省空间，只保留两行滚动数组
        int m = a.length();
        int n = b.length();
        int[] prev = new int[n + 1];
        int[] curr = new int[n + 1];
        // 初始化第一行：空串到 b 的距离
        for (int j = 0; j <= n; j++) {
            prev[j] = j;
        }
        for (int i = 1; i <= m; i++) {
            curr[0] = i;
            for (int j = 1; j <= n; j++) {
                // 删除（a[i-1] 删除）：prev[j] + 1
                // 插入（a 中插入 b[j-1]）：curr[j-1] + 1
                // 替换：字符相同则不操作，否则 +1
                int del = prev[j] + 1;
                int ins = curr[j - 1] + 1;
                int rep = prev[j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1);
                curr[j] = Math.min(del, Math.min(ins, rep));
            }
            // 交换行，进入下一轮
            int[] tmp = prev;
            prev = curr;
            curr = tmp;
        }
        return prev[n];
    }

    /**
     * 模糊匹配判定：关键词与目标文本满足以下任一条件即视为命中：
     * 1. 目标文本包含关键词（含任意子串包含，如"入耳式有线耳机"包含"耳机"）；
     * 2. 关键词与目标文本的编辑距离不超过阈值 max(1, len/3)；
     * 3. 目标文本的某个"词块"（按非中文字符分隔）与关键词编辑距离不超过 1；
     * 4. 目标文本的任意子串与关键词编辑距离不超过 max(1, len/5)
     *    （子串级模糊：中文连续文本无分隔，支持"耳塞"近似"耳机"等错字/近音）。
     * <p>
     * 注意：本方法只做"加法"（判命中），不做"减法"——SQL LIKE 已命中的候选
     * 不应再被此方法二次过滤掉，否则会导致"部分商品搜不到"。
     *
     * @param text    目标文本（商品名/描述）
     * @param keyword 搜索关键词（含同义词扩展后的单个词）
     * @return 是否模糊命中
     */
    public static boolean fuzzyMatch(String text, String keyword) {
        if (text == null || text.isEmpty() || keyword == null || keyword.isEmpty()) {
            return false;
        }
        // 1. 包含关系直接命中（子串包含，覆盖中文无分隔场景）
        if (text.contains(keyword)) {
            return true;
        }
        // 2. 整体编辑距离判定
        int threshold = Math.max(1, keyword.length() / 3);
        if (distance(text, keyword) <= threshold) {
            return true;
        }
        // 3. 词块级判定：按标点/空白/字母数字边界切分后逐一比较
        for (String token : text.split("[\\p{P}\\p{Z}\\s]+")) {
            if (token.isEmpty()) {
                continue;
            }
            // 词块与关键词长度接近时才比较，避免长商品名误命中
            if (Math.abs(token.length() - keyword.length()) <= 1
                    && distance(token, keyword) <= 1) {
                return true;
            }
        }
        // 4. 子串级模糊：滑动窗口扫描文本的短子串，与关键词做小编辑距离比较
        //    中文商品名/描述往往是无分隔连续文本，词块切分无法切出子词；
        //    这里对 len(keyword)±2 的子串做比较，让"耳塞"能命中"入耳式耳塞"等近似。
        int kLen = keyword.length();
        if (kLen >= 2) {
            int subThreshold = Math.max(1, kLen / 5);
            int maxLen = Math.min(text.length(), kLen + 2);
            for (int len = Math.max(2, kLen - 2); len <= maxLen; len++) {
                for (int i = 0; i + len <= text.length(); i++) {
                    String sub = text.substring(i, i + len);
                    if (distance(sub, keyword) <= subThreshold) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
