import { serve } from "https://deno.land/std@0.224.0/http/server.ts";

interface ChatTurn {
  role: "user" | "model";
  text: string;
}

interface CopilotRequest {
  hardware_id?: string;
  messages?: ChatTurn[];
  lat?: number;
  lon?: number;
  speed_kmh?: number;
  bearing?: number;
  province?: string;
}

interface PlaceCandidate {
  name: string;
  address: string;
  lat: number;
  lon: number;
  distanceKm: number;
  category: string;
}

function haversineKm(lat1: number, lon1: number, lat2: number, lon2: number): number {
  const R = 6371;
  const dLat = ((lat2 - lat1) * Math.PI) / 180;
  const dLon = ((lon2 - lon1) * Math.PI) / 180;
  const a =
    Math.sin(dLat / 2) ** 2 +
    Math.cos((lat1 * Math.PI) / 180) *
      Math.cos((lat2 * Math.PI) / 180) *
      Math.sin(dLon / 2) ** 2;
  return Math.round(R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a)) * 10) / 10;
}

function buildOverpassFilters(query: string, radius: number, lat: number, lon: number): string {
  const q = query.toLowerCase();
  const around = `(around:${radius},${lat},${lon})`;
  const parts: string[] = [];

  if (q.includes("dừng nghỉ") || q.includes("trạm dừng") || q.includes("cao tốc") || q.includes("rest")) {
    parts.push(`nwr["highway"~"services|rest_area"]${around};`);
  }
  if (q.includes("xăng") || q.includes("dầu") || q.includes("fuel")) {
    parts.push(`nwr["amenity"="fuel"]${around};`);
  }
  if (q.includes("sạc") || q.includes("điện") || q.includes("charging")) {
    parts.push(`nwr["amenity"="charging_station"]${around};`);
  }
  if (
    q.includes("ăn") ||
    q.includes("cơm") ||
    q.includes("phở") ||
    q.includes("bún") ||
    q.includes("quán") ||
    q.includes("nhà hàng") ||
    q.includes("food")
  ) {
    parts.push(`nwr["amenity"~"restaurant|fast_food|food_court"]${around};`);
  }
  if (q.includes("cà phê") || q.includes("cafe") || q.includes("coffee")) {
    parts.push(`nwr["amenity"="cafe"]${around};`);
  }
  if (q.includes("sửa xe") || q.includes("gara") || q.includes("lốp") || q.includes("vá")) {
    parts.push(`nwr["shop"~"car_repair|tyres"]${around};`);
  }
  if (q.includes("bệnh viện") || q.includes("phòng khám") || q.includes("thuốc")) {
    parts.push(`nwr["amenity"~"hospital|clinic|pharmacy"]${around};`);
  }
  if (q.includes("atm") || q.includes("ngân hàng")) {
    parts.push(`nwr["amenity"~"atm|bank"]${around};`);
  }
  if (q.includes("khách sạn") || q.includes("nhà nghỉ") || q.includes("hotel")) {
    parts.push(`nwr["tourism"~"hotel|motel|guest_house"]${around};`);
  }

  if (parts.length === 0) {
    parts.push(`nwr["amenity"~"restaurant|fuel|cafe|parking"]${around};`);
  }
  return parts.join("\n");
}

async function searchOverpassPlaces(
  query: string,
  lat: number,
  lon: number,
  radiusMeters: number,
): Promise<PlaceCandidate[]> {
  const radius = Math.min(Math.max(radiusMeters, 2000), 45000);
  const filters = buildOverpassFilters(query, radius, lat, lon);
  const overpassQuery = `[out:json][timeout:8];\n(\n${filters}\n);\nout center 12;`;

  try {
    const resp = await fetch("https://overpass-api.de/api/interpreter", {
      method: "POST",
      headers: {
        "Content-Type": "application/x-www-form-urlencoded",
        "User-Agent": "AutoCarOS/1.0",
      },
      body: `data=${encodeURIComponent(overpassQuery)}`,
    });
    if (!resp.ok) return [];

    const data = await resp.json();
    const elements = Array.isArray(data.elements) ? data.elements : [];

    const mapped: PlaceCandidate[] = elements
      .map((el: Record<string, unknown>) => {
        const center = el.center as { lat?: number; lon?: number } | undefined;
        const pLat = typeof el.lat === "number" ? el.lat : center?.lat;
        const pLon = typeof el.lon === "number" ? el.lon : center?.lon;
        if (typeof pLat !== "number" || typeof pLon !== "number") return null;

        const tags = (el.tags as Record<string, string> | undefined) ?? {};
        const category = tags.highway || tags.amenity || tags.shop || tags.tourism || "địa điểm";
        const name = tags.name || tags["name:vi"] || (category === "services" || category === "rest_area" ? "Trạm dừng nghỉ" : "");
        if (!name) return null;

        const address = [tags["addr:street"], tags["addr:district"], tags["addr:city"]]
          .filter(Boolean)
          .join(", ");

        return {
          name,
          address,
          lat: pLat,
          lon: pLon,
          distanceKm: haversineKm(lat, lon, pLat, pLon),
          category,
        };
      })
      .filter((x: PlaceCandidate | null): x is PlaceCandidate => x !== null)
      .sort((a: PlaceCandidate, b: PlaceCandidate) => a.distanceKm - b.distanceKm);

    // Deduplicate by name
    const seen = new Set<string>();
    const unique: PlaceCandidate[] = [];
    for (const item of mapped) {
      const key = item.name.toLowerCase();
      if (!seen.has(key)) {
        seen.add(key);
        unique.push(item);
      }
      if (unique.length >= 4) break;
    }
    return unique;
  } catch (err) {
    console.error("Overpass error:", err);
    return [];
  }
}

async function searchNominatimFallback(
  query: string,
  lat: number,
  lon: number,
): Promise<PlaceCandidate[]> {
  try {
    const delta = 0.35; // ~35km viewbox
    const viewbox = `${lon - delta},${lat + delta},${lon + delta},${lat - delta}`;
    const url =
      `https://nominatim.openstreetmap.org/search?q=${encodeURIComponent(query)}` +
      `&format=jsonv2&countrycodes=vn&limit=4&viewbox=${viewbox}&bounded=1`;

    const resp = await fetch(url, {
      headers: {
        "User-Agent": "AutoCarOS/1.0 (automotive-copilot)",
        "Accept-Language": "vi",
      },
    });
    if (!resp.ok) return [];

    const items = await resp.json();
    if (!Array.isArray(items)) return [];

    return items
      .map((item: Record<string, unknown>) => {
        const pLat = Number(item.lat);
        const pLon = Number(item.lon);
        if (!Number.isFinite(pLat) || !Number.isFinite(pLon)) return null;
        const display = String(item.display_name ?? "");
        const shortName = String(item.name || display.split(",")[0] || "Địa điểm");
        return {
          name: shortName,
          address: display,
          lat: pLat,
          lon: pLon,
          distanceKm: haversineKm(lat, lon, pLat, pLon),
          category: String(item.type ?? "place"),
        };
      })
      .filter((x: PlaceCandidate | null): x is PlaceCandidate => x !== null)
      .sort((a: PlaceCandidate, b: PlaceCandidate) => a.distanceKm - b.distanceKm);
  } catch (err) {
    console.error("Nominatim error:", err);
    return [];
  }
}

async function searchFreePlaces(
  query: string,
  lat: number,
  lon: number,
  radiusMeters: number,
): Promise<PlaceCandidate[]> {
  const primary = await searchOverpassPlaces(query, lat, lon, radiusMeters);
  if (primary.length > 0) return primary;
  return await searchNominatimFallback(query, lat, lon);
}

const GEMINI_TOOLS = [
  {
    functionDeclarations: [
      {
        name: "search_places",
        description:
          "Tìm địa điểm thực tế quanh vị trí xe hiện tại (quán ăn, trạm dừng nghỉ cao tốc, cây xăng, trạm sạc, gara sửa xe, nhà thuốc, quán cà phê, khách sạn...) từ OpenStreetMap (miễn phí).",
        parameters: {
          type: "OBJECT",
          properties: {
            query: {
              type: "STRING",
              description: "Từ khóa tìm kiếm tiếng Việt, ví dụ: 'trạm dừng nghỉ cao tốc', 'quán cơm', 'cây xăng', 'gara ô tô'",
            },
            radius_meters: {
              type: "INTEGER",
              description: "Bán kính tìm kiếm tính bằng mét (2000 đến 45000). Nếu đang chạy cao tốc nên để 25000-40000.",
            },
          },
          required: ["query"],
        },
      },
      {
        name: "execute_car_action",
        description:
          "Thực thi thao tác trên xe hoặc mở Google Maps dẫn đường sau khi tài xế đã chọn/xác nhận.",
        parameters: {
          type: "OBJECT",
          properties: {
            action: {
              type: "STRING",
              enum: [
                "NAVIGATE_GOOGLE_MAPS",
                "OPEN_YOUTUBE",
                "OPEN_BLUETOOTH",
                "BT_PLAY_PAUSE",
                "BT_NEXT",
                "BT_PREV",
                "VOLUME_UP",
                "VOLUME_DOWN",
                "BRIGHTNESS_UP",
                "BRIGHTNESS_DOWN",
                "NIGHT_MODE_ON",
                "NIGHT_MODE_OFF",
                "OPEN_DASHCAM",
                "MINIMIZE_APP",
                "OPEN_CAR_APPS",
                "CHECK_VIOLATIONS",
              ],
            },
            target_name: {
              type: "STRING",
              description: "Tên địa điểm cần dẫn đường (dùng khi action = NAVIGATE_GOOGLE_MAPS).",
            },
            lat: {
              type: "NUMBER",
              description: "Vĩ độ địa điểm (dùng khi action = NAVIGATE_GOOGLE_MAPS).",
            },
            lon: {
              type: "NUMBER",
              description: "Kinh độ địa điểm (dùng khi action = NAVIGATE_GOOGLE_MAPS).",
            },
          },
          required: ["action"],
        },
      },
    ],
  },
];

serve(async (req) => {
  if (req.method !== "POST") {
    return new Response("Method Not Allowed", { status: 405 });
  }

  try {
    const geminiKey = Deno.env.get("GEMINI_API_KEY") ?? "";

    if (!geminiKey) {
      return Response.json(
        {
          reply: "Trợ lý AI chưa được cấu hình Gemini API Key trên máy chủ.",
          error: "Missing GEMINI_API_KEY",
        },
        { status: 503 },
      );
    }

    const body: CopilotRequest = await req.json();
    const messages = body.messages ?? [];
    if (messages.length === 0) {
      return Response.json({ error: "Missing messages" }, { status: 400 });
    }

    const lat = body.lat ?? 21.0285;
    const lon = body.lon ?? 105.8542;
    const speedKmh = body.speed_kmh ?? 0;
    const province = body.province?.trim() || "Việt Nam";
    const isHighway = speedKmh >= 60;

    const systemPrompt =
      `Bạn là trợ lý lái xe thông minh AutoCar OS nói tiếng Việt tự nhiên, ngắn gọn (tối đa 2-3 câu, KHÔNG dùng ký tự markdown như *, # để loa xe đọc mượt). ` +
      `Bối cảnh hiện tại: xe đang ở khu vực ${province} (tọa độ ${lat.toFixed(4)}, ${lon.toFixed(4)}), tốc độ ${speedKmh} km/h` +
      (isHighway ? " (đang chạy tốc độ cao / có thể đang trên cao tốc)." : ".") +
      ` Quy tắc: ` +
      `1) Nếu tài xế hỏi tìm chỗ ăn, trạm dừng nghỉ, cây xăng, gara, quán cà phê...: LUÔN gọi tool search_places trước để lấy dữ liệu thật; nếu đang đi cao tốc nên gọi 1-2 phương án phù hợp (ví dụ trạm dừng nghỉ trên cao tốc và/hoặc quán gần lối ra), đọc rõ tên và khoảng cách km, rồi hỏi tài xế chọn phương án nào. ` +
      `2) Khi tài xế chọn địa điểm (ví dụ 'ăn trên cao tốc', 'chọn quán đầu tiên'), hãy hỏi xác nhận ngắn gọn 'Có cần mình mở Google Maps dẫn đường tới [Tên] không?' (trừ khi họ đã nói rõ 'dẫn đường luôn'). ` +
      `3) Khi tài xế đồng ý ('có', 'ok', 'chuyển đi', 'dẫn đường'), gọi execute_car_action với NAVIGATE_GOOGLE_MAPS kèm đúng lat, lon, target_name của địa điểm đó. ` +
      `4) Nếu tài xế yêu cầu chỉnh âm lượng, độ sáng, mở YouTube/nhạc/cam hành trình/thu nhỏ/kiểm tra phạt nguội bằng câu tự nhiên, gọi execute_car_action tương ứng.`;

    const contents: Array<Record<string, unknown>> = messages.slice(-8).map((m) => ({
      role: m.role === "model" ? "model" : "user",
      parts: [{ text: m.text }],
    }));

    const model = Deno.env.get("GEMINI_MODEL") ?? "gemini-2.5-flash-lite";
    const geminiUrl = `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent?key=${geminiKey}`;

    let pendingAction: Record<string, unknown> | null = null;
    let finalReply = "Mình chưa nghe rõ, bạn nói lại giúp mình nhé.";

    for (let round = 0; round < 3; round++) {
      const gResp = await fetch(geminiUrl, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          systemInstruction: { parts: [{ text: systemPrompt }] },
          contents,
          tools: GEMINI_TOOLS,
          generationConfig: {
            temperature: 0.4,
            maxOutputTokens: 260,
          },
        }),
      });

      if (!gResp.ok) {
        const errText = await gResp.text();
        console.error("Gemini error:", gResp.status, errText);
        return Response.json(
          { reply: "Kết nối AI tạm thời bị gián đoạn, bạn thử lại sau nhé." },
          { status: 502 },
        );
      }

      const gJson = await gResp.json();
      const candidate = gJson.candidates?.[0];
      const modelContent = candidate?.content;
      const parts = Array.isArray(modelContent?.parts) ? modelContent.parts : [];

      const functionCalls = parts.filter((p: Record<string, unknown>) => p.functionCall);
      const textParts = parts
        .filter((p: Record<string, unknown>) => typeof p.text === "string")
        .map((p: Record<string, unknown>) => p.text as string);

      if (textParts.length > 0) {
        finalReply = textParts.join(" ").trim();
      }

      if (functionCalls.length === 0) {
        break;
      }

      contents.push(modelContent);
      const functionResponseParts: Array<Record<string, unknown>> = [];

      for (const fcPart of functionCalls) {
        const fc = fcPart.functionCall as { name: string; args?: Record<string, unknown> };
        if (fc.name === "search_places") {
          const query = String(fc.args?.query ?? "trạm dừng nghỉ");
          const radius = Number(fc.args?.radius_meters ?? (isHighway ? 30000 : 10000));
          const found = await searchFreePlaces(query, lat, lon, radius);
          functionResponseParts.push({
            functionResponse: {
              name: "search_places",
              response: {
                places: found,
                source: "OpenStreetMap (Overpass/Nominatim)",
              },
            },
          });
        } else if (fc.name === "execute_car_action") {
          pendingAction = {
            type: String(fc.args?.action ?? ""),
            targetName: fc.args?.target_name ? String(fc.args.target_name) : null,
            lat: typeof fc.args?.lat === "number" ? fc.args.lat : null,
            lon: typeof fc.args?.lon === "number" ? fc.args.lon : null,
          };
          functionResponseParts.push({
            functionResponse: {
              name: "execute_car_action",
              response: { status: "executed", action: pendingAction },
            },
          });
        }
      }

      contents.push({
        role: "user",
        parts: functionResponseParts,
      });
    }

    return Response.json({
      reply: finalReply,
      action: pendingAction,
    });
  } catch (err) {
    return Response.json({ error: String(err) }, { status: 500 });
  }
});
