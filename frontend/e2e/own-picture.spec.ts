import AxeBuilder from '@axe-core/playwright'
import { expect, type Locator, type Page, test } from '@playwright/test'
import type { FakeServer } from '../src/test/server'
import { useFakeApi } from './fake'
import { expectComfortableTargets, expectNoSidewaysScroll, picture, SIZES, striped } from './helpers'

const RED = [192, 57, 43]
const YELLOW = [241, 196, 15]

const dialog = (page: Page) => page.getByRole('dialog', { name: 'Place your picture' })
const own = (page: Page) => page.getByRole('radio', { name: 'Your own', exact: true })
const mine = (page: Page) => page.getByRole('button', { name: 'Your menu, Robin' }).locator('img[src^="/api/me/pictures/"]')
const choose = async (page: Page, width = 1600, height = 400) => {
  await page.getByLabel(/^(Add your own|Replace your picture)$/).setInputFiles(await striped(page, width, height))
  await expect(dialog(page)).toBeVisible()
}
const save = async (page: Page) => {
  await dialog(page).getByRole('button', { name: 'Use this picture' }).click()
  await expect(dialog(page)).toBeHidden()
}
const drag = async (page: Page, x: number, y: number) => {
  const box = await dialog(page).getByTestId('frame').boundingBox()
  if (!box) throw new Error('No frame')
  const from = { x: box.x + box.width / 2, y: box.y + box.height / 2 }
  await page.mouse.move(from.x, from.y)
  await page.mouse.down()
  await page.mouse.move(from.x + x, from.y + y, { steps: 4 })
  await page.mouse.up()
}

/** How large the picture that was sent is, and its colour in the middle. */
const arrived = async (page: Page, server: FakeServer) => {
  const sent = [...server.pictures.values()].at(-1)
  if (!sent) throw new Error('Nothing was sent')
  return page.evaluate(async (bytes) => {
    const bitmap = await createImageBitmap(new Blob([new Uint8Array(bytes)]))
    const brush = new OffscreenCanvas(bitmap.width, bitmap.height).getContext('2d')
    brush?.drawImage(bitmap, 0, 0)
    return { width: bitmap.width, height: bitmap.height, color: [...(brush?.getImageData(bitmap.width / 2, bitmap.height / 2, 1, 1).data ?? [])].slice(0, 3) }
  }, [...sent])
}
const expectColor = (color: number[], wanted: number[]) => color.forEach((part, index) => expect(Math.abs(part - (wanted[index] ?? 0))).toBeLessThan(12))

const slide = async (slider: Locator, key: string) => {
  await slider.focus()
  await slider.press(key)
}

test('the part that was dragged into the circle is kept, and shown at once', async ({ page }) => {
  const server = await useFakeApi(page)
  await page.goto('/profile')
  await choose(page)
  await drag(page, 2000, 0)
  await save(page)
  await expect(own(page)).toBeChecked()
  await expect(own(page)).toBeFocused()
  await expect(mine(page)).toBeVisible()
  const { width, height, color } = await arrived(page, server)
  expect([width, height]).toEqual([400, 400])
  expectColor(color, RED)

  await page.reload()
  await expect(own(page)).toBeChecked()
  await expect(mine(page)).toBeVisible()
})

test('a picture is placed with the keyboard alone', async ({ page }) => {
  const server = await useFakeApi(page)
  await page.goto('/profile')
  await choose(page)
  const sideways = dialog(page).getByRole('slider', { name: 'From left to right' })
  await expect(dialog(page).getByRole('slider', { name: 'From top to bottom' })).toBeDisabled()
  await slide(sideways, 'End')
  await slide(dialog(page).getByRole('slider', { name: 'Zoom' }), 'End')
  await expect(dialog(page).getByRole('slider', { name: 'From top to bottom' })).toBeEnabled()
  await dialog(page).getByRole('button', { name: 'Use this picture' }).press('Enter')
  await expect(own(page)).toBeChecked()
  const { width, height, color } = await arrived(page, server)
  expect([width, height]).toEqual([100, 100])
  expectColor(color, YELLOW)
})

test('a large picture is made small before it is sent', async ({ page }) => {
  const server = await useFakeApi(page)
  await page.goto('/profile')
  await choose(page, 3000, 2800)
  await save(page)
  expect(await arrived(page, server)).toMatchObject({ width: 768, height: 768 })
})

test('a picture that is not used leaves everything as it was', async ({ page }) => {
  const server = await useFakeApi(page)
  await page.goto('/profile')
  await choose(page)
  await dialog(page).getByRole('button', { name: 'Cancel' }).click()
  await expect(dialog(page)).toBeHidden()
  await expect(page.getByLabel('Add your own')).toBeFocused()
  await expect(own(page)).toHaveCount(0)
  expect(server.pictures.size).toBe(0)
  await choose(page)
  await expect(dialog(page)).toBeVisible()
})

test('a picture that is not saved stays in the dialog, to be tried again', async ({ page }) => {
  const server = await useFakeApi(page)
  await page.goto('/profile')
  server.fail('PUT', /^\/me\/picture$/, 500)
  await choose(page)
  await drag(page, 2000, 0)
  await dialog(page).getByRole('button', { name: 'Use this picture' }).click()
  await expect(dialog(page).getByRole('alert')).toBeVisible()
  await expect(own(page)).toHaveCount(0)
  await save(page)
  await expect(own(page)).toBeChecked()
  expectColor((await arrived(page, server)).color, RED)
})

test('something that is no picture says so', async ({ page }) => {
  await useFakeApi(page)
  await page.goto('/profile')
  await page.getByLabel('Add your own').setInputFiles({ name: 'notes.png', mimeType: 'image/png', buffer: Buffer.from('no picture') })
  await expect(page.getByText(/^This picture can't be opened/)).toBeVisible()
  await expect(dialog(page)).toBeHidden()
})

test('it stays while something else is shown, until it is replaced or removed', async ({ page }) => {
  const server = await useFakeApi(page)
  await page.goto('/profile')
  await choose(page)
  await save(page)
  await page.getByText('The dungeon').click()
  await expect(page.getByRole('radio', { name: 'The dungeon' })).toBeChecked()
  await expect(mine(page)).toHaveCount(0)
  await page.getByText('Your own', { exact: true }).click()
  await expect(own(page)).toBeChecked()
  await expect.poll(() => server.requests.filter(({ method, path }) => method === 'PUT' && path === '/me').at(-1)?.body).toMatchObject({ picture: 'own' })

  const before = await mine(page).getAttribute('src')
  await choose(page, 400, 1600)
  await save(page)
  await expect(page.getByLabel('Replace your picture')).toBeFocused()
  await expect(mine(page)).not.toHaveAttribute('src', before ?? '')

  await page.getByRole('button', { name: 'Remove your picture' }).click()
  await expect(own(page)).toHaveCount(0)
  await expect(page.getByLabel('Add your own')).toBeFocused()
  await expect(mine(page)).toHaveCount(0)
  await expect(page.getByRole('radio', { name: 'The dungeon' })).toBeChecked()
})

test('a picture that cannot be removed is still there', async ({ page }) => {
  const server = await useFakeApi(page)
  await page.goto('/profile')
  await choose(page)
  await save(page)
  server.fail('DELETE', /^\/me\/picture$/, 500)
  await page.getByRole('button', { name: 'Remove your picture' }).click()
  await expect(page.getByText(/^Not removed/)).toBeVisible()
  await expect(own(page)).toBeChecked()
})

test('a server from before this does not offer it', async ({ page }) => {
  await useFakeApi(page, { ownPictures: false })
  await page.goto('/profile')
  await expect(page.getByRole('radio', { name: 'The tavern' })).toBeVisible()
  await expect(page.getByLabel('Add your own')).toHaveCount(0)
})

for (const { name: size, ...viewport } of SIZES) {
  test.describe(size, () => {
    test.use({ viewport })

    test('bringing a picture looks right', async ({ page }) => {
      await useFakeApi(page)
      await page.goto('/profile')
      await expect(page.getByLabel('Add your own')).toBeAttached()
      await picture(page, `own-picture-${size}-none`)
      await choose(page, 1600, 900)
      await slide(dialog(page).getByRole('slider', { name: 'Zoom' }), 'PageUp')
      await picture(page, `own-picture-${size}-placing`, false)
      await expectComfortableTargets(page)
      const { violations } = await new AxeBuilder({ page }).include('[role=dialog]').withTags(['wcag2a', 'wcag2aa', 'wcag21aa', 'wcag22aa']).analyze()
      expect(violations.map(({ id }) => id)).toEqual([])
      await save(page)
      await expect(own(page)).toBeChecked()
      await expectNoSidewaysScroll(page)
      await expectComfortableTargets(page)
      await picture(page, `own-picture-${size}-shown`)
    })
  })
}
