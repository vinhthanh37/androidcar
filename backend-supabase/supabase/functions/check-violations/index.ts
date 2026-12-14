import { serve } from "https://deno.land/std@0.224.0/http/server.ts";
import { createClient } from "https://esm.sh/@supabase/supabase-js@2.45.4";

interface RawViolation {
  violation_time: string;
  location: string;
  behavior: string;
  status: string;
  detection_unit?: string;
}

function normalizePlate(plate: string): string {
  return plate.replace(/[-.\s]/g, "").toUpperCase().trim();
}

async function sha256Hex(input: string): Promise<string> {
  const data = new TextEncoder().encode(input);
  const hashBuffer = await crypto.subtle.digest("SHA-256", data);
  return Array.from(new Uint8Array(hashBuffer))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

async function queryViolationProvider(
  plate: string,
  vehicleType: number,
): Promise<RawViolation[]> {
  const endpoint = Deno.env.get("VIOLATION_API_ENDPOINT") ?? "PLACEHOLDER_VIOLATION_API_ENDPOINT";

  if (endpoint.startsWith("PLACEHOLDER_")) {
    // Demo/Mock response when no external CSGT/Captcha-solver endpoint is configured
    return [];
  }

  try {
    const resp = await fetch(endpoint, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        license_plate: plate,
        vehicle_type: vehicleType,
      }),
    });
    if (!resp.ok) return [];
    const data = await resp.json();
    const list = Array.isArray(data) ? data : (data.violations ?? data.data ?? []);
    return list.map((item: Record<string, unknown>) => ({
      violation_time: String(item.violation_time ?? item.thoiGian ?? ""),
      location: String(item.location ?? item.diaDiem ?? ""),
      behavior: String(item.behavior ?? item.hanhVi ?? ""),
      status: String(item.status ?? item.trangThai ?? "CHƯA XỬ PHẠT").toUpperCase(),
      detection_unit: String(item.detection_unit ?? item.donViPhatHien ?? ""),
    }));
  } catch {
    return [];
  }
}

serve(async (req) => {
  if (req.method !== "POST") {
    return new Response("Method Not Allowed", { status: 405 });
  }

  try {
    const supabase = createClient(
      Deno.env.get("SUPABASE_URL")!,
      Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!,
    );

    const body = await req.json().catch(() => ({}));
    const hardwareId: string | undefined = body.hardware_id;
    const rawPlate: string | undefined = body.license_plate;
    const vehicleTypeInput: number | undefined = body.vehicle_type;
    const autoCheckInput: boolean | undefined = body.auto_check_violation;

    const targets: Array<{ hardware_id: string; license_plate: string; vehicle_type: number }> = [];

    if (hardwareId || rawPlate) {
      // Manual / device-triggered lookup
      const normalized = rawPlate ? normalizePlate(rawPlate) : undefined;
      if (hardwareId && normalized) {
        await supabase.from("devices").upsert({
          hardware_id: hardwareId,
          license_plate: normalized,
          vehicle_type: vehicleTypeInput ?? 1,
          auto_check_violation: autoCheckInput ?? true,
          last_seen_at: new Date().toISOString(),
        });
        targets.push({
          hardware_id: hardwareId,
          license_plate: normalized,
          vehicle_type: vehicleTypeInput ?? 1,
        });
      } else if (hardwareId) {
        const { data: dev } = await supabase
          .from("devices")
          .select("hardware_id, license_plate, vehicle_type")
          .eq("hardware_id", hardwareId)
          .maybeSingle();
        if (dev?.license_plate) {
          targets.push({
            hardware_id: dev.hardware_id,
            license_plate: normalizePlate(dev.license_plate),
            vehicle_type: dev.vehicle_type ?? 1,
          });
        }
      }
    } else {
      // Cron job mode: scan all devices with license_plate != null and auto_check_violation = true
      const { data: devices } = await supabase
        .from("devices")
        .select("hardware_id, license_plate, vehicle_type")
        .not("license_plate", "is", null)
        .eq("auto_check_violation", true);

      for (const dev of devices ?? []) {
        if (dev.license_plate) {
          targets.push({
            hardware_id: dev.hardware_id,
            license_plate: normalizePlate(dev.license_plate),
            vehicle_type: dev.vehicle_type ?? 1,
          });
        }
      }
    }

    let insertedCount = 0;

    for (const target of targets) {
      const violations = await queryViolationProvider(target.license_plate, target.vehicle_type);
      const pending = violations.filter((v) =>
        v.status.includes("CHƯA XỬ PHẠT") || v.status === "PENDING"
      );

      for (const v of pending) {
        const hash = await sha256Hex(`${target.license_plate}|${v.violation_time}|${v.location}`);
        const { data: inserted } = await supabase
          .from("traffic_violations")
          .upsert(
            {
              hardware_id: target.hardware_id,
              license_plate: target.license_plate,
              violation_hash: hash,
              violation_time: v.violation_time,
              location: v.location,
              behavior: v.behavior,
              status: "CHƯA XỬ PHẠT",
              detection_unit: v.detection_unit ?? "",
              is_notified: false,
            },
            { onConflict: "violation_hash", ignoreDuplicates: true },
          )
          .select("id");

        if (inserted && inserted.length > 0) {
          insertedCount += inserted.length;
        }
      }
    }

    // If single device requested, return its current violations list
    let deviceViolations: unknown[] = [];
    if (hardwareId) {
      const { data } = await supabase
        .from("traffic_violations")
        .select("*")
        .eq("hardware_id", hardwareId)
        .order("created_at", { ascending: false });
      deviceViolations = data ?? [];
    }

    return Response.json({
      ok: true,
      checked_devices: targets.length,
      new_violations_inserted: insertedCount,
      violations: deviceViolations,
    });
  } catch (err) {
    return Response.json({ error: String(err) }, { status: 500 });
  }
});
