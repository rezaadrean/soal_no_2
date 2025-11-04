# Soal no 2
Buatkan BPMN untuk proses checkout di marketplace, termasuk penjelasan mengenai service yang digunakan serta ilustrasi BPMN-nya dalam test code tersebut.


## Cara runing
Di folder proyek ini:
   ```bash
   mvn -q -Dtest=CheckoutProcessTest test
   ```

## Arsitektur proses (service / topic)
- `cart.validate` → validasi keranjang
- `pricing.compute` → hitung ongkir & diskon
- `inventory.reserve` → kunci stok
- `payment.intent.create` → buat payment intent
- **ReceiveTask** `Await Payment Status` (message `payment.status`) + **Boundary Timer** 15 menit
- Gateway: jika `paymentStatus == SUCCESS` →
  - `order.create` → buat order
  - `shipping.arrange` → atur pengiriman
  - `notify.success` → notifikasi sukses
- Jika `FAILED` atau **timeout** →
  - `inventory.release` → lepas stok
  - `notify.failure` → notifikasi gagal

## Diagram BPMN bisa di liat juga di https://bpmn.io/

![Checkout BPMN](C:\Users\rezaa\OneDrive\Pictures\diagram.svg)

