"use server";

import { revalidatePath } from "next/cache";
import { getTranslations } from "next-intl/server";
import { api, problemCode } from "@/lib/api/client";
import { requireSession } from "@/lib/session/session";

/**
 * Accepting the terms of use from the banner of the account zone (ADR 0016).
 *
 * No redirect: the banner can sit above a player, and accepting must not reload
 * what the person is watching. Revalidating the zone is what makes it disappear.
 */

export type TermsFormState = {
  /** Already translated, ready to render. */
  error?: string;
};

export async function acceptTerms(
  _previous: TermsFormState,
  formData: FormData,
): Promise<TermsFormState> {
  const session = await requireSession();
  const t = await getTranslations("Terms");
  const versionId = String(formData.get("version_id") ?? "");

  let result;
  try {
    result = await api(session.accessToken).POST("/me/terms-acceptance", {
      body: { version_id: versionId },
    });
  } catch {
    return { error: t("failed") };
  }

  if (result.data) {
    revalidatePath("/[locale]/app", "layout");
    return {};
  }
  if (problemCode(result.error) === "LEGAL_VERSION_NOT_CURRENT") {
    // Another version came out while the banner was open: it now names that one.
    revalidatePath("/[locale]/app", "layout");
    return { error: t("changed") };
  }
  return { error: t("failed") };
}
