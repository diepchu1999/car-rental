# Nguồn ảnh phố Việt

Ảnh do AI tạo

- Công cụ tạo ảnh — OpenAI ImageGen qua Codex.
- Ngày tạo — 11/12/2026 (giờ Việt Nam).
- Bản gốc PNG 1536 × 1024 — [pho-viet-goc.png](../../../car-rental-docs/brand/pho-viet-goc.png).
- SHA-256 bản gốc — `66c613c8358bc13d95943af3cbe243b958da940f5673081cf35a088d9c6bedb7`.
- Bản dùng trong ứng dụng — `pho-viet.webp` (1500 × 1000, 223.266 byte) và `pho-viet-nho.webp` (800 × 533, 84.134 byte).
- Tech Owner duyệt dùng ảnh cho AresOto ngày 12/12/2026. OpenAI chuyển giao cho người dùng các quyền mà OpenAI có đối với đầu ra, trong phạm vi pháp luật cho phép. [Điều khoản OpenAI, mục Content](https://openai.com/policies/terms-of-use/#content)

## Lệnh tạo ảnh

```js
tools.image_gen__imagegen({
  prompt:
    "Create a single realistic editorial automotive photograph only, landscape 3:2, suitable for a Vietnamese local self-drive car rental website with warm ivory and deep petrol accents. Seen from street-level at front three-quarter angle: a beautiful muted pale-silver blue-gray compact sedan parked on a quiet Vietnamese city street, vehicle nose pointing left, vehicle centered just to the right of image center (at x ~61%), the entire car visible with generous padding on all sides for a landscape crop. Street of ochre/pastel Vietnamese urban shophouses, faded petrol green timber shutters, fine overhanging tropical foliage, a couple of distant parked scooters. Lovely early morning sidelight, subtle tree shadows, warm concrete in foreground, natural color film look, upscale contemporary travel editorial, grounded, architecture in soft focus, no humans as focal point. No visible legible brand badges/numberplates, no text of any kind, no overlays, no graphic elements, no frame, no UI. Keep car at about mid-height (y 54%) readable when cropped for a short mobile banner.",
  transparent_background: false,
});
```
