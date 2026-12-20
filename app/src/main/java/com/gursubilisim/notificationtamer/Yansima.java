package com.gursubilisim.notificationtamer;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Gizli sistem sınıflarına erişim için yansıma yardımcıları. Eski Xposed API'sindeki
 * XposedHelpers'ın modülün kullandığı kısmının karşılığı; yeni API bu yardımcıları sağlamıyor.
 * Alanlar ve metotlar sınıf zincirinde (üst sınıflar dahil) aranır, bulunanlar önbelleğe alınır.
 */
final class Yansima {
    private Yansima() {
    }

    private static final Map<String, Field> ALANLAR = new ConcurrentHashMap<>();
    private static final Map<String, Method> METOTLAR = new ConcurrentHashMap<>();
    /** Önbellekte "bulunamadı" kaydı için. */
    private static final Field ALAN_YOK;
    private static final Method METOT_YOK;

    static {
        try {
            ALAN_YOK = Yansima.class.getDeclaredField("ALANLAR");
            METOT_YOK = Object.class.getMethod("toString");
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    static Class<?> sinif(String ad, ClassLoader yukleyici) {
        try {
            return Class.forName(ad, false, yukleyici);
        } catch (ClassNotFoundException e) {
            NoClassDefFoundError h = new NoClassDefFoundError(ad);
            h.initCause(e);
            throw h;
        }
    }

    /** Alan; yoksa null. */
    static Field alanVarsa(Class<?> sinif, String ad) {
        String anahtar = sinif.getName() + '#' + ad + '@' + System.identityHashCode(sinif);
        Field f = ALANLAR.get(anahtar);
        if (f == null) {
            f = ALAN_YOK;
            for (Class<?> c = sinif; c != null; c = c.getSuperclass()) {
                try {
                    Field bulunan = c.getDeclaredField(ad);
                    bulunan.setAccessible(true);
                    f = bulunan;
                    break;
                } catch (NoSuchFieldException ignored) {
                }
            }
            ALANLAR.put(anahtar, f);
        }
        return f == ALAN_YOK ? null : f;
    }

    /** Alan; yoksa NoSuchFieldError. */
    static Field alan(Class<?> sinif, String ad) {
        Field f = alanVarsa(sinif, ad);
        if (f == null) throw new NoSuchFieldError(sinif.getName() + "#" + ad);
        return f;
    }

    static Object nesneAlani(Object nesne, String ad) {
        try {
            return alan(nesne.getClass(), ad).get(nesne);
        } catch (IllegalAccessException e) {
            throw new IllegalAccessError(e.getMessage());
        }
    }

    static int tamsayiAlani(Object nesne, String ad) {
        try {
            return alan(nesne.getClass(), ad).getInt(nesne);
        } catch (IllegalAccessException e) {
            throw new IllegalAccessError(e.getMessage());
        }
    }

    static void tamsayiAlaniYaz(Object nesne, String ad, int deger) {
        try {
            alan(nesne.getClass(), ad).setInt(nesne, deger);
        } catch (IllegalAccessException e) {
            throw new IllegalAccessError(e.getMessage());
        }
    }

    /** Yalnızca bu sınıfta tanımlı, parametre türleri birebir eşleşen metot; yoksa null. */
    static Method metotTamVarsa(Class<?> sinif, String ad, Class<?>... turler) {
        try {
            Method m = sinif.getDeclaredMethod(ad, turler);
            m.setAccessible(true);
            return m;
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    /**
     * Metodu adına ve verilen değerlere uyan parametre türlerine göre bulup çağırır (sınıf zincirinde).
     * Metot yoksa NoSuchMethodError. Metodun kendi istisnası olduğu gibi (sarılmadan) fırlatılır.
     */
    static Object cagir(Object nesne, String ad, Object... degerler) {
        Method m = metotBul(nesne.getClass(), ad, degerler);
        try {
            return m.invoke(nesne, degerler);
        } catch (InvocationTargetException e) {
            Throwable neden = e.getCause();
            if (neden instanceof RuntimeException) throw (RuntimeException) neden;
            if (neden instanceof Error) throw (Error) neden;
            throw new RuntimeException(neden);
        } catch (IllegalAccessException e) {
            throw new IllegalAccessError(e.getMessage());
        }
    }

    private static Method metotBul(Class<?> sinif, String ad, Object[] degerler) {
        StringBuilder anahtar = new StringBuilder(sinif.getName()).append('#').append(ad)
                .append('@').append(System.identityHashCode(sinif));
        for (Object d : degerler) anahtar.append(',').append(d == null ? "null" : d.getClass().getName());
        String a = anahtar.toString();
        Method m = METOTLAR.get(a);
        if (m == null) {
            m = METOT_YOK;
            ara:
            for (Class<?> c = sinif; c != null; c = c.getSuperclass()) {
                for (Method aday : c.getDeclaredMethods()) {
                    if (aday.getName().equals(ad) && uyar(aday.getParameterTypes(), degerler)) {
                        aday.setAccessible(true);
                        m = aday;
                        break ara;
                    }
                }
            }
            METOTLAR.put(a, m);
        }
        if (m == METOT_YOK) throw new NoSuchMethodError(sinif.getName() + "#" + ad);
        return m;
    }

    private static boolean uyar(Class<?>[] turler, Object[] degerler) {
        if (turler.length != degerler.length) return false;
        for (int i = 0; i < turler.length; i++) {
            Class<?> t = turler[i];
            Object d = degerler[i];
            if (d == null) {
                if (t.isPrimitive()) return false;
                continue;
            }
            if (t.isPrimitive()) t = kutu(t);
            if (!t.isInstance(d)) return false;
        }
        return true;
    }

    private static Class<?> kutu(Class<?> ilkel) {
        if (ilkel == int.class) return Integer.class;
        if (ilkel == boolean.class) return Boolean.class;
        if (ilkel == long.class) return Long.class;
        if (ilkel == float.class) return Float.class;
        if (ilkel == double.class) return Double.class;
        if (ilkel == byte.class) return Byte.class;
        if (ilkel == short.class) return Short.class;
        if (ilkel == char.class) return Character.class;
        return Void.class;
    }
}
