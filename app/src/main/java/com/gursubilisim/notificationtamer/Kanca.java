package com.gursubilisim.notificationtamer;

import java.lang.reflect.Member;

/**
 * Çerçeveden bağımsız kanca katmanı. SistemKancasi yalnızca bunu kullanır; iki giriş
 * (ModernGiris: libxposed API 101+, EskiGiris: eski Xposed API 82) kendi çerçevesinin kanca
 * yöntemini bu arayüze bağlar.
 */
final class Kanca {
    private Kanca() {
    }

    interface Kancaci {
        /** Metodu kancalar. Başarısızlıkta istisna fırlatır. */
        void kancala(Member hedef, Isleyici isleyici) throws Throwable;

        /** Çerçevenin günlüğüne (LSPosed günlüğü) yazar. */
        void gunluk(String ileti);

        /** Çerçevenin adı, sürümü ve kullanılan API; Günlük ve kancalar penceresinde görünür. */
        String cerceve();
    }

    /** Kancalanan metot çağrılmadan önce ve sonra çalışır. */
    abstract static class Isleyici {
        void once(Cagri c) throws Throwable {
        }

        void sonra(Cagri c) throws Throwable {
        }
    }

    /** Bir kancalı çağrının durumu. arg dizisinde yapılan değişiklik özgün metoda geçer. */
    static final class Cagri {
        final Object nesne;
        final Object[] arg;
        Object sonuc;
        Throwable hata;
        boolean atla;
        boolean sonucDegisti;

        Cagri(Object nesne, Object[] arg) {
            this.nesne = nesne;
            this.arg = arg;
        }

        /** once içinde: özgün metot çalışmaz, bu değer döner. sonra içinde: dönen değer değişir. */
        void sonucAyarla(Object deger) {
            sonuc = deger;
            hata = null;
            atla = true;
            sonucDegisti = true;
        }
    }
}
