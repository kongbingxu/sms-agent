package com.br.sms.agentcommon.cipher;

import java.text.DecimalFormat;
import java.util.Arrays;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CipherStringUtils extends org.apache.commons.lang.StringUtils {

    private static final Logger log = LoggerFactory.getLogger(CipherStringUtils.class);

    public CipherStringUtils() {
    }

    public static Double objectToDouble(Object o) {
        return o != null && !o.toString().equals("") ? Double.parseDouble(o.toString()) : (double) 0.0F;
    }

    public static Integer objectToInteger(Object o) {
        return o != null && !o.toString().equals("") ? Integer.parseInt(formatNumber(o)) : 0;
    }

    public static Long objectToLong(Object o) {
        return o != null && !o.toString().equals("") ? Long.parseLong(formatNumber(o)) : 0L;
    }

    public static String formatNumber(Object object) {
        if (object != null && !object.toString().equals("")) {
            DecimalFormat myformat3 = new DecimalFormat();
            myformat3.applyPattern("0");
            String result = myformat3.format(Double.parseDouble(object.toString()));
            return result;
        } else {
            return "0";
        }
    }

    public static String formatDouble(String data, int num) {
        String formatdata = "0.00";

        try {
            DecimalFormat myformat3 = new DecimalFormat();
            if (num == 2) {
                myformat3.applyPattern("##0.00");
            }

            if (num == 4) {
                myformat3.applyPattern("##0.0000");
            }

            double n = Double.parseDouble(data);
            formatdata = myformat3.format(n);
        } catch (Exception e) {
            log.warn("formatDouble failed, num={}", num, e);
        }

        return formatdata;
    }

    public static String formatDouble(String data) {
        if (!"".equals(data) && data != null) {
            if (data.equals("-1")) {
                return "-1";
            } else if (data.equals("-1.0")) {
                return "-1.0";
            } else {
                long result = Math.round(Double.parseDouble(data));
                long jd = 0L;
                int b1 = 0;
                String resulttmp = "" + result;
                if (resulttmp.length() > 1) {
                    if (Integer.parseInt("" + resulttmp.charAt(1)) > 4) {
                        b1 = Integer.parseInt("" + resulttmp.charAt(0)) + 1;
                    } else {
                        b1 = Integer.parseInt("" + resulttmp.charAt(0));
                    }

                    jd = (long) ((double) b1 * Math.pow((double) 10.0F, (double) (resulttmp.length() - 1)));
                } else {
                    jd = result;
                }

                return "" + jd;
            }
        } else {
            return "0";
        }
    }

    public static boolean isEmpty(String value) {
        return value == null || value.length() == 0;
    }

    public static boolean isNotEmpty(String value) {
        return !isEmpty(value);
    }

    public static boolean isJson(String result) {
        return (result.startsWith("{") && result.endsWith("}"))
                || (result.startsWith("[") && result.endsWith("]"));
    }

    public static boolean isNotJson(String result) {
        return (!result.startsWith("{")) || (!result.endsWith("}"));
    }

    public static boolean isValue(String value) {
        return (!isBlank(value)) && (!"-1".equals(value));
    }

    public static String formatbdData(String data, int num) {
        String formatdata = "0.0";

        try {
            DecimalFormat myformat3 = new DecimalFormat();
            if (num == 2) {
                myformat3.applyPattern("##0.0");
            }

            double n = Double.parseDouble(data);
            formatdata = myformat3.format(n);
        } catch (Exception ex) {
            log.warn("formatbdData failed, num={}", num, ex);
        }

        return formatdata;
    }

    public static boolean isNotBlank(String str) {
        boolean blank = !isBlank(str);
        if (blank && equalsIgnoreCase(str, "null")) {
            blank = false;
        }

        return blank;
    }

    public static boolean isInArray(String rs, String[] rsEnums) {
        List<String> list = Arrays.asList(rsEnums);
        return list.contains(rs);
    }

}
