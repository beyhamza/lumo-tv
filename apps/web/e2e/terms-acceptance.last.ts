import { execFileSync } from "node:child_process";
import { randomUUID } from "node:crypto";
import path from "node:path";
import { expect, test, type Browser, type Page } from "@playwright/test";
import { composeArgs, composeEnv, stackMode } from "./support/stack";

/**
 * Acceptance of the terms of use, version by version (S16B-09, ADR 0016).
 *
 * Runs after every other project: publishing terms changes the registration form
 * and every session's shell. It removes what it published, because a stack kept
 * with `E2E_KEEP_STACK` is adopted by the next run, whose setup signs up through a
 * form that would then have a box to tick.
 *
 * Promoting the administrator goes through the database, as it does in production
 * (ADR 0015 §2): no endpoint grants the right. So this spec needs the Docker stack.
 */
test.skip(stackMode === "external", "needs psql in the stack's database container");
test.describe.configure({ mode: "serial" });

const REPOSITORY_ROOT = path.resolve(__dirname, "../../..");

function sql(statement: string) {
  execFileSync(
    "docker",
    [...composeArgs, "exec", "-T", "postgres", "psql", "-U", "lumo", "-d", "lumo_e2e", "-c", statement],
    { cwd: REPOSITORY_ROOT, env: { ...process.env, ...composeEnv }, stdio: "pipe" },
  );
}

function forgetTerms() {
  sql(`DELETE FROM legal_acceptance;
       DELETE FROM legal_document_version WHERE document_type = 'TERMS_OF_USE';`);
}

const BANNER = { name: "Conditions d'utilisation" };

async function signUp(page: Page, options: { acceptTerms: boolean }) {
  const email = `e2e-terms-${randomUUID()}@test.example`;
  await page.goto("/fr/register");

  const submit = page.locator('button[type="submit"]');
  await expect(async () => {
    await page.locator('input[name="email"]').fill(email);
    await page.locator('input[name="password"]').fill(randomUUID());
    await expect(page.locator('input[name="email"]')).toHaveValue(email);
    if (options.acceptTerms) {
      // The rule: no ticking, no account.
      await expect(submit).toBeDisabled();
      await page.locator('input[name="accept_terms"]').check();
    }
    await expect(submit).toBeEnabled();
  }).toPass({ timeout: 15_000 });

  await submit.click();
  await expect(page).toHaveURL(/\/fr\/app$/);
  return email;
}

async function publishTerms(admin: Page, options: { requireAcceptance: boolean }) {
  await admin.goto("/fr/app/admin/legal");
  await admin
    .locator("section", { has: admin.getByRole("heading", { name: /conditions générales d'utilisation/i }) })
    .getByRole("button", { name: "Nouveau brouillon" })
    .click();
  await expect(admin.locator('textarea[name="body_fr"]')).toBeVisible();

  await admin.locator('input[name="title_fr"]').fill("Conditions d'utilisation");
  await admin.locator('input[name="title_en"]').fill("Terms of use");
  await admin.locator('textarea[name="body_fr"]').fill(`Texte de test ${randomUUID()}`);
  await admin.locator('textarea[name="body_en"]').fill(`Test text ${randomUUID()}`);
  await admin.getByRole("button", { name: "Enregistrer et relire avant publication" }).click();

  if (options.requireAcceptance) {
    await admin.locator('input[name="requires_acceptance"]').check();
  }
  await admin.getByRole("button", { name: "Publier", exact: true }).click();
  await expect(admin).toHaveURL(/notice=published/);
}

async function newPage(browser: Browser): Promise<Page> {
  return (await browser.newContext()).newPage();
}

test.beforeAll(forgetTerms);
test.afterAll(forgetTerms);

test("une version des CGU s'accepte à l'inscription, et seule une version qui le demande réinvite", async ({
  browser,
}) => {
  test.slow();

  // Nothing published: no box, and no banner.
  const adminPage = await newPage(browser);
  const adminEmail = await signUp(adminPage, { acceptTerms: false });
  await expect(adminPage.getByRole("region", BANNER)).toHaveCount(0);
  sql(`UPDATE "user" SET is_admin = true WHERE email = '${adminEmail}';`);

  // The first version: the box appears, and whoever ticks it is not invited.
  await publishTerms(adminPage, { requireAcceptance: false });
  const userPage = await newPage(browser);
  await signUp(userPage, { acceptTerms: true });
  await expect(userPage.getByRole("region", BANNER)).toHaveCount(0);

  // The administrator accepted nothing, having registered before any terms existed.
  await adminPage.goto("/fr/app");
  await expect(adminPage.getByRole("region", BANNER)).toBeVisible();

  // A correction asks nothing of someone who has accepted.
  await publishTerms(adminPage, { requireAcceptance: false });
  await userPage.goto("/fr/app");
  await expect(userPage.getByRole("heading", { level: 1 }).first()).toBeVisible();
  await expect(userPage.getByRole("region", BANNER)).toHaveCount(0);

  // A version that asks invites, and blocks nothing while it does.
  await publishTerms(adminPage, { requireAcceptance: true });
  await userPage.goto("/fr/app/sources");
  const banner = userPage.getByRole("region", BANNER);
  await expect(banner).toBeVisible();
  await expect(banner.getByRole("link", { name: "Lire les conditions" })).toHaveAttribute("href", "/fr/terms");
  await expect(userPage.getByRole("heading", { level: 1 }).first()).toBeVisible();

  // Accepting takes the banner away, in place, and it stays away.
  await banner.getByRole("button", { name: "J'accepte" }).click();
  await expect(banner).toHaveCount(0);
  await expect(userPage).toHaveURL(/\/fr\/app\/sources$/);
  await userPage.reload();
  await expect(userPage.getByRole("region", BANNER)).toHaveCount(0);
});
