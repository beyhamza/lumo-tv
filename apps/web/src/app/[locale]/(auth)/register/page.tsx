import type { Metadata } from "next";
import { getTranslations, setRequestLocale } from "next-intl/server";
import { SignUpForm } from "@/components/auth/SignUpForm";
import { hrefFor } from "@/i18n/navigation";
import type { Locale } from "@/i18n/routing";
import { api } from "@/lib/api/client";
import { fetchedResource } from "@/lib/api/fetched";
import { pageMetadata } from "@/lib/seo/metadata";

export async function generateMetadata({
  params,
}: PageProps<"/[locale]/register">): Promise<Metadata> {
  const { locale } = await params;
  const t = await getTranslations({ locale, namespace: "Auth" });

  return pageMetadata({
    locale: locale as Locale,
    href: "/register",
    title: t("registerMetaTitle"),
    description: t("registerMetaDescription"),
    index: false,
  });
}

export default async function RegisterPage({
  params,
}: PageProps<"/[locale]/register">) {
  const { locale } = await params;
  setRequestLocale(locale);

  const t = await getTranslations("Auth");

  // Read at each visit, so that this page is dynamic: a prerendered form would
  // carry the version in force at build time, or no box at all. With no answer the
  // form draws no box and the account is invited afterwards (ADR 0016).
  const terms = await fetchedResource(
    () => api().GET("/legal/{document_type}", { params: { path: { document_type: "TERMS_OF_USE" } } }),
    "LEGAL_DOCUMENT_NOT_PUBLISHED",
  );

  return (
    <div className="w-full max-w-sm">
      <h1 className="text-2xl font-semibold tracking-tight">
        {t("registerTitle")}
      </h1>
      <p className="text-muted-foreground mt-2 text-sm">
        {t("registerSubtitle")}
      </p>

      {/* The email form is the whole of registration, as on the sign-in page:
          Google is out of 0.2.0 (docs/backlog/dette.md §1). */}
      <div className="mt-8">
        <SignUpForm
          terms={
            terms.state === "ok"
              ? { versionId: terms.data.id, href: hrefFor(locale as Locale, "/terms") }
              : null
          }
        />
      </div>

      <p className="text-muted-foreground mt-6 text-sm">
        {t("haveAccount")}{" "}
        <a href={hrefFor(locale as Locale, "/login")} className="text-foreground underline underline-offset-4">
          {t("toLogin")}
        </a>
      </p>
    </div>
  );
}
