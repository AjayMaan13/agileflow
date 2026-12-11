import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Member } from '../core/models';
import { MembersPanel } from './members-panel';

describe('MembersPanel', () => {
  const members: Member[] = [
    { userId: 1, email: 'ada@example.com', name: 'Ada', role: 'OWNER' },
    { userId: 2, email: 'bob@example.com', name: 'Bob', role: 'MEMBER' },
  ];
  let fixture: ComponentFixture<MembersPanel>;
  let panel: HTMLElement;

  async function show(currentUserId: number): Promise<void> {
    fixture = TestBed.createComponent(MembersPanel);
    fixture.componentRef.setInput('members', members);
    fixture.componentRef.setInput('currentUserId', currentUserId);
    await fixture.whenStable();
    panel = fixture.nativeElement;
  }

  const buttons = () => [...panel.querySelectorAll('button')].map((b) => b.textContent?.trim());

  it('lets the owner add and remove people', async () => {
    await show(1);

    expect(panel.querySelector('input[type="email"]')).not.toBeNull();
    expect(buttons()).toContain('Remove');
  });

  it('lets a member only leave', async () => {
    await show(2);

    expect(panel.querySelector('input[type="email"]')).toBeNull();
    expect(buttons()).toEqual(['Leave board']);
  });

  it('emits the trimmed email and clears the box', async () => {
    await show(1);
    const emitted: string[] = [];
    fixture.componentInstance.added.subscribe((email) => emitted.push(email));
    const input = panel.querySelector<HTMLInputElement>('input[type="email"]')!;
    input.value = '  carol@example.com ';

    panel.querySelector('form')!.dispatchEvent(new Event('submit', { cancelable: true }));

    expect(emitted).toEqual(['carol@example.com']);
    expect(input.value).toBe('');
  });

  it('ignores an empty email', async () => {
    await show(1);
    const emitted: string[] = [];
    fixture.componentInstance.added.subscribe((email) => emitted.push(email));

    panel.querySelector('form')!.dispatchEvent(new Event('submit', { cancelable: true }));

    expect(emitted).toEqual([]);
  });
});
