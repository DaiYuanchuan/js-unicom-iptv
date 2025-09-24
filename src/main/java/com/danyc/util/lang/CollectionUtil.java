package com.danyc.util.lang;

import com.danyc.common.constant.NumberConstant;

import java.io.File;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * <p>集合相关工具类</p>
 * <p>2022-03-07 17:50</p>
 *
 * @author Dan
 **/
public class CollectionUtil {

    /**
     * 数组中元素未找到的下标，值为-1
     */
    public static final int INDEX_NOT_FOUND = NumberConstant.INTEGER_MINUS_ONE;

    public static boolean isEmpty(Collection<?> collection) {
        return (collection == null || collection.isEmpty());
    }

    public static boolean isEmpty(Map<?, ?> map) {
        return (map == null || map.isEmpty());
    }

    /**
     * 集合是否为非空
     *
     * @param collection 集合
     * @return 是否为非空
     */
    public static boolean isNotEmpty(Collection<?> collection) {
        return (collection != null && !collection.isEmpty());
    }

    /**
     * Map是否为非空
     *
     * @param map map数据
     * @return 是否为非空
     */
    public static boolean isNotEmpty(Map<?, ?> map) {
        return (map != null && !map.isEmpty());
    }

    /**
     * list分割 分批次处理工具
     *
     * @param collections   需要分割的集合 (List LinkedHashSet TreeSet LinkedList)
     * @param maxBatchTasks 最大需要执行的任务数量
     * @param <T>           集合对象
     * @return 分割后的集合以集合嵌套的形式输出
     */
    public static <T> List<List<T>> collectionCutting(Collection<T> collections, Long maxBatchTasks) {
        if (isEmpty(collections)) {
            return new ArrayList<>();
        }
        // 集合数量小于最大任务数量时，直接返回
        if (collections.size() <= maxBatchTasks) {
            return new ArrayList<>(Collections.singletonList(new ArrayList<>(collections)));
        }

        // 计算切分次数
        long limit = (collections.size() + maxBatchTasks - 1) / maxBatchTasks;
        return Stream.iterate(0, n -> n + 1)
                .limit(limit)
                .parallel()
                .map(a -> collections.stream()
                        .skip(a * maxBatchTasks)
                        .limit(maxBatchTasks)
                        .parallel()
                        .collect(Collectors.toList()))
                .collect(Collectors.toList());
    }

    // ==================================================== 数组相关 ====================================================

    /**
     * 数组是否为空
     *
     * @param <T>   数组元素类型
     * @param array 数组
     * @return 是否为空
     */
    public static <T> boolean isEmpty(T[] array) {
        return array == null || array.length == 0;
    }

    /**
     * 字节数组是否为空
     *
     * @param bytes 字节数组
     * @return 是否为空
     */
    public static boolean isEmpty(byte[] bytes) {
        return bytes == null || bytes.length == 0;
    }

    /**
     * 字节数组是否非空
     *
     * @param bytes 字节数组
     * @return 是否为空
     */
    public static boolean isNotEmpty(byte[] bytes) {
        return !isEmpty(bytes);
    }

    /**
     * 数组是否为非空
     *
     * @param <T>   数组元素类型
     * @param array 数组
     * @return 是否为非空
     */
    public static <T> boolean isNotEmpty(T[] array) {
        return (null != array && array.length != 0);
    }

    /**
     * 数组转为ArrayList
     *
     * @param <T>    集合元素类型
     * @param values 数组
     * @return ArrayList对象
     */
    @SafeVarargs
    public static <T> List<T> toList(T... values) {
        if (isEmpty(values)) {
            return new ArrayList<>();
        }
        final List<T> arrayList = new ArrayList<>(values.length);
        Collections.addAll(arrayList, values);
        return arrayList;
    }

    /**
     * 文件是否为空，文件对象为null，文件长度为0
     *
     * @param file 文件对象
     * @return 是否为空
     */
    public static boolean isEmpty(File file) {
        return file == null || !file.exists() || file.length() == NumberConstant.INTEGER_ZERO;
    }

    /**
     * 数组中是否包含元素
     *
     * @param array 数组
     * @param value 被检查的元素
     * @return 是否包含
     */
    public static boolean contains(final byte[] array, final byte value) {
        return indexOf(array, value) > INDEX_NOT_FOUND;
    }

    /**
     * 返回数组中指定元素所在位置，未找到返回{@link #INDEX_NOT_FOUND}
     *
     * @param array 数组
     * @param value 被检查的元素
     * @return 数组中指定元素所在位置，未找到返回{@link #INDEX_NOT_FOUND}
     */
    public static int indexOf(final byte[] array, final byte value) {
        if (isNotEmpty(array)) {
            for (int i = 0; i < array.length; i++) {
                if (value == array[i]) {
                    return i;
                }
            }
        }
        return INDEX_NOT_FOUND;
    }

    /**
     * array数组是否以prefix开头
     * <ul>
     *     <li>array和prefix为同一个数组（即array == prefix），返回{@code true}</li>
     *     <li>array或prefix为空数组（null或length为0的数组），返回{@code true}</li>
     *     <li>prefix长度大于array，返回{@code false}</li>
     * </ul>
     *
     * @param array  数组
     * @param prefix 前缀
     * @return 是否开头
     */
    public static boolean startWith(final byte[] array, final byte... prefix) {
        if (array == prefix) {
            return true;
        }
        if (isEmpty(array)) {
            return isEmpty(prefix);
        }
        if (prefix.length > array.length) {
            return false;
        }

        return isSubEquals(array, 0, prefix);
    }

    /**
     * 是否局部匹配，相当于对比以下子串是否相等
     * <pre>
     *     array1[offset1, subArray.length]
     *                  ||
     *               subArray
     * </pre>
     *
     * @param array    数组
     * @param offset   开始位置
     * @param subArray 子数组
     * @return 是否局部匹配
     */
    public static boolean isSubEquals(final byte[] array, final int offset, final byte... subArray) {
        if (array == subArray) {
            return true;
        }
        if (array.length < subArray.length) {
            return false;
        }
        return regionMatches(array, offset, subArray, 0, subArray.length);
    }

    /**
     * 是否局部匹配，相当于对比以下子串是否相等
     * <pre>
     *     array1[offset1 : offset1 + length]
     *                  ||
     *     array2[offset2 : offset2 + length]
     * </pre>
     *
     * @param array1  第一个数组
     * @param offset1 第一个数组开始位置
     * @param array2  第二个数组
     * @param offset2 第二个数组开始位置
     * @param length  检查长度
     * @return 是否局部匹配
     */
    public static boolean regionMatches(final byte[] array1, final int offset1,
                                        final byte[] array2, final int offset2, final int length) {
        if (array1.length < offset1 + length) {
            throw new IndexOutOfBoundsException("[byte1] length must be >= [offset1 + length]");
        }
        if (array2.length < offset2 + length) {
            throw new IndexOutOfBoundsException("[byte2] length must be >= [offset2 + length]");
        }

        for (int i = 0; i < length; i++) {
            if (array1[i + offset1] != array2[i + offset2]) {
                return false;
            }
        }
        return true;
    }
}
