# Snake Game (Java)

Yılanları bilgisayarın oynattığı, konsolda çalışan bir yılan oyunu. İki yılan aynı yeme ulaşmak için yarışır ve her hamlede en kısa yolu **BFS (Breadth-First Search)** ile bulur.

```
=== SNAKE GAME ===
Time left: 7.916 s
Food: (15,9)
Snake 0 [speed=2] score=5115 (alive)
Snake 1 [speed=1] score=10250 (alive)
(press q + Enter to quit)
```

> Bu proje bir üniversite dersi kapsamında, öğrenmek amacıyla yapılmıştır.

## Öne çıkanlar

- **BFS ile yol bulma:** Yılanlar her hamleden önce yolu yeniden hesaplar.
- **Hazır koleksiyon kullanılmadan yazılan veri yapıları:** Yılanın gövdesi için çift yönlü bağlı liste, BFS için FIFO kuyruk.
- **Çarpışma kontrolü:** Birbirine çarpan veya aynı hücreye giren iki yılan da ölür.
- **Puan haritası:** Yeme yakın hücreler daha çok puan verir, yemi yemek +2000 puan kazandırır.
- **Kayıt dosyası:** Oyunun her adımı `log.txt` dosyasına yazılır.

## Çalıştırma

Bilgisayarda bir JDK kurulu ve `java` ile `javac` komutları PATH'te olmalıdır.

**Windows:** `game.bat` dosyasına çift tıkla.

**Elle:**

```
javac -d bin src/*.java
java -cp bin SnakeGame
```

Oyun, 10 saniye boyunca yem yenmezse veya bütün yılanlar ölürse biter. Erken çıkmak için `q` yazıp Enter'a bas.

## Dosyalar

| Dosya | Görevi |
|---|---|
| `src/SnakeGame.java` | Oyun döngüsü, BFS, hareket, çarpışma, puan ve çizim |
| `src/Snake.java` | Tek bir yılanın bilgileri |
| `src/MyDoublyLinkedList.java` | Yılanın gövdesini tutan çift yönlü bağlı liste |
| `src/MyQueue.java` | BFS'in kullandığı FIFO kuyruk |

## Proje hakkında

Üniversite dersi için hazırlanmış bir grup projesidir. Sınıf yapısı, metot imzaları, açıklama yorumlarının çoğu ve `game.bat` ders tarafından verilen şablondan gelir. Şablondaki boş metotların içi proje kapsamında doldurulmuştur.
