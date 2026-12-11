import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ConfirmButton } from './confirm-button';

describe('ConfirmButton', () => {
  let fixture: ComponentFixture<ConfirmButton>;
  let button: HTMLButtonElement;
  let confirmed: number;

  beforeEach(async () => {
    fixture = TestBed.createComponent(ConfirmButton);
    fixture.componentRef.setInput('label', 'Delete task');
    fixture.componentRef.setInput('confirmLabel', 'Really?');
    confirmed = 0;
    fixture.componentInstance.confirmed.subscribe(() => confirmed++);
    await fixture.whenStable();
    button = fixture.nativeElement.querySelector('button');
  });

  async function click(): Promise<void> {
    button.click();
    await fixture.whenStable();
  }

  it('asks again before confirming', async () => {
    await click();

    expect(button.textContent).toContain('Really?');
    expect(confirmed).toBe(0);
  });

  it('confirms on the second click', async () => {
    await click();
    await click();

    expect(confirmed).toBe(1);
    expect(button.textContent).toContain('Delete task');
  });

  it('forgets the first click when focus leaves', async () => {
    await click();
    button.dispatchEvent(new Event('blur'));
    await fixture.whenStable();
    await click();

    expect(confirmed).toBe(0);
    expect(button.textContent).toContain('Really?');
  });
});
