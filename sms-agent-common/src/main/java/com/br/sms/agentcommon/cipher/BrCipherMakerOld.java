package com.br.sms.agentcommon.cipher;

import java.io.UnsupportedEncodingException;

import org.apache.commons.codec.binary.Base64;

class BrCipherMakerOld {
    static final String sp = "Α";
    private static final String[] keys = new String[]{
            "c849a06defd23bac", "c9e50bfe3ccbe05a", "025371b9fef1098f", "0b74d38da0a8789d",
            "89b66e0f0917d044", "afb283dbd5a1c950", "b898901aded8d6a9", "385baab99a0038c6",
            "17360f5c5de62d1e", "9f057500d30f94fa"};
    private static final int keysLen;
    static final byte[] CHUNK_SEPARATOR;

    private BrCipherMakerOld() {
    }

    public static BrCipherMakerOld getInstance() {
        return BrCipherMakerHolder.instance;
    }

    public int indexFor(String src) {
        int idx = src.hashCode() % keysLen;
        return Math.abs(idx);
    }

    public String encode(String orginal) {
        if (CipherStringUtils.isBlank(orginal)) {
            return orginal;
        } else {
            int idx = this.indexFor(orginal);
            String key = keys[idx];
            String mw = this.encode(orginal, key);
            if (CipherStringUtils.isNotBlank(mw)) {
                int lt = mw.length();
                int s = Math.abs(mw.hashCode() % lt);
                if (s == 0) {
                    s = 2;
                }

                String idxs = "" + idx;
                mw = CipherStringUtils.substring(mw, 0, s) + "Α" + idxs + CipherStringUtils.substring(mw, s);
            }

            return mw;
        }
    }

    public String decode(String text) {
        try {
            if (!CipherStringUtils.isBlank(text) && CipherStringUtils.contains(text, "Α")) {
                String key = "";
                String[] txts = CipherStringUtils.split(text, "Α");
                if (txts.length > 1) {
                    String src = txts[0];
                    String srcEnd = txts[1];
                    int idx = Integer.parseInt(CipherStringUtils.substring(srcEnd, 0, 1));
                    src = src + CipherStringUtils.substring(srcEnd, 1);
                    key = keys[idx];
                    return this.decode(src, key);
                } else {
                    return null;
                }
            } else {
                return text;
            }
        } catch (Exception var7) {
            return text;
        }
    }

    private String encode(String orginal, String key) {
        int cyc = key.length();
        char[] keyChar = key.toLowerCase().toCharArray();
        int[] off = new int[cyc];

        for(int i = 0; i < cyc; ++i) {
            off[i] = keyChar[i] - 97;
        }

        int len = orginal.length();
        char[] orgChar = orginal.toCharArray();
        int i = 0;

        for(int j = 0; i < len; ++i) {
            if (orgChar[i] != ' ') {
                orgChar[i] = (char)(orgChar[i] + off[j % cyc]);
                ++j;
            }
        }

        try {
            return Base64.encodeBase64URLSafeString((new String(orgChar)).getBytes("utf-8"));
        } catch (UnsupportedEncodingException e) {
            e.printStackTrace();
            return null;
        }
    }

    private String decode(String text, String key) {
        try {
            text = new String((new Base64(0, CHUNK_SEPARATOR, true)).decode(text), "utf-8");
        } catch (UnsupportedEncodingException e) {
            e.printStackTrace();
        }

        int cyc = key.length();
        char[] keyChar = key.toLowerCase().toCharArray();
        int[] off = new int[cyc];

        for(int i = 0; i < cyc; ++i) {
            off[i] = keyChar[i] - 97;
        }

        int len = text.length();
        char[] orgChar = text.toCharArray();
        int i = 0;

        for(int j = 0; i < len; ++i) {
            if (orgChar[i] != ' ') {
                orgChar[i] = (char)(orgChar[i] - off[j % cyc]);
                ++j;
            }
        }

        return new String(orgChar);
    }



    static {
        keysLen = keys.length;
        CHUNK_SEPARATOR = new byte[]{13, 10};
    }

    public static class BrCipherMakerHolder {
        public static BrCipherMakerOld instance = new BrCipherMakerOld();

        public BrCipherMakerHolder() {
        }
    }
}