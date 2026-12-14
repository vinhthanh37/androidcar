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
  rating: number | null;
  openNow: boolean | null;
  distanceKm: number;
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

async function searchGooglePlaces(
  apiKey: string,
  query: string,
  lat: number,
  lon: number,
  radiusMeters: number,
): Promise<PlaceCandidate[]> {
  if (!apiKey) return [];

  const body = {
    textQuery: query,
    languageCode: "vi",
    maxResultCount: 4,
    locationBias: {
      circle: {
        center: { latitude: lat, longitude: lon },
        radius: Math.min(Math.max(radiusMeters, 1000), 50000),
      },
    },
  };

  const resp = await fetch("https://places.googleapis.com/v1/places:searchText", {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      "X-Goog-Api-Key": apiKey,
      // Minimal FieldMask to optimize Google Places API billing tier
      "X-Goog-FieldMask":
        "places.displayName,places.formattedAddress,places.location,places.rating,places.currentOpeningHours.openNow",
    },
    body: JSON.stringify(body),
  });

  if (!resp.ok) {
    console.error("Google Places error:", resp.status, await resp.text());
    return [];
  }

  const data = await resp.json();
  const places = Array.isArray(data.places) ? data.places : [];
  return places
    .map((p: Record<string, unknown>) => {
      const loc = p.location as { latitude?: number; longitude?: number } | undefined;
      const pLat = loc?.latitude ?? lat;
      const pLon = loc?.longitude ?? lon;
      const displayName = p.displayName as { text?: string } | undefined;
      const openHours = p.currentOpeningHours as { openNow?: boolean } | undefined;
      return {
        name: displayName?.text ?? "Địa điểm",
        address: (p.formattedAddress as string) ?? "",
        lat: pLat,
        lon: pLon,
        rating: typeof p.rating === "number" ? p.rating : null,
        openNow: typeof openHours?.openNow === "boolean" ? openHours.openNow : null,
        distanceKm: haversineKm(lat, lon, pLat, pLon),
      };
    })
    .sort((a: PlaceCandidate, b: PlaceCandidate) => a.distanceKm - b.distanceKm);
}

const GEMINI_TOOLS = [
  {
    functionDeclarations: [
      {
        name: "search_places",
        description:
          "Tìm địa điểm thực tế quanh vị trí xe hiện tại (quán ăn, trạm dừng nghỉ cao tốc, cây xăng, trạm sạc, gara sửa xe, nhà thuốc, quán cà phê, khách sạn...) qua Google Places.",
        parameters: {
          type: "OBJECT",
          properties: {
            query: {
              type: "STRING",
              description: "Từ khóa tìm kiếm tiếng Việt, ví dụ: 'trạm dừng nghỉ cao tốc', 'quán cơm', 'cây xăng', 'gara ô tô'",
            },
            radius_meters: {
              type: "INTEGER",
              description: "Bán kính tìm kiếm tính bằng mét (1000 đến 50000). Nếu đang chạy cao tốc nên để 25000-40000.",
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
    const placesKey = Deno.env.get("GOOGLE_PLACES_API_KEY") ?? "";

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

    // Allow up to 3 tool-call rounds (e.g. search_places -> model summary, or execute_car_action -> confirmation)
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
          const found = await searchGooglePlaces(placesKey, query, lat, lon, radius);
          functionResponseParts.push({
            functionResponse: {
              name: "search_places",
              response: {
                places: found,
                note: placesKey ? "ok" : "GOOGLE_PLACES_API_KEY not configured",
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
