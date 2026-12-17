import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

export interface RadarAxis {
  label: string;
  value: number | null;
  comparison?: number | null;
}

interface Point {
  x: number;
  y: number;
}

const WIDTH = 440;
const HEIGHT = 330;
const CENTRE: Point = { x: WIDTH / 2, y: HEIGHT / 2 };
const RADIUS = 108;
const LABEL_GAP = 14;
const LINE_HEIGHT = 12;
const LINE_LENGTH = 16;

const figure = new Intl.NumberFormat('en-GB', { maximumFractionDigits: 2 });

function rounded(value: number): number {
  return Math.round(value * 10) / 10;
}

export function radarPoint(index: number, count: number, distance: number): Point {
  const angle = -Math.PI / 2 + (index * 2 * Math.PI) / count;
  return {
    x: rounded(CENTRE.x + distance * Math.cos(angle)),
    y: rounded(CENTRE.y + distance * Math.sin(angle)),
  };
}

export function radarPolygon(values: readonly (number | null | undefined)[], max: number): string {
  return values
    .map((value, index) => {
      const share = max > 0 ? Math.min(1, Math.max(0, (value ?? 0) / max)) : 0;
      const point = radarPoint(index, values.length, RADIUS * share);
      return `${point.x},${point.y}`;
    })
    .join(' ');
}

export function wrapped(label: string): string[] {
  const lines: string[] = [];
  for (const word of label.split(/\s+/).filter(Boolean)) {
    const last = lines.at(-1);
    if (last !== undefined && `${last} ${word}`.length <= LINE_LENGTH) {
      lines[lines.length - 1] = `${last} ${word}`;
    } else {
      lines.push(word);
    }
  }
  return lines;
}

export function radarValue(value: number | null | undefined): string {
  return typeof value === 'number' ? figure.format(value) : 'No data';
}

@Component({
  selector: 'ov-radar-chart',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (drawable()) {
      <svg [attr.viewBox]="viewBox" role="img" [attr.aria-label]="label()" focusable="false">
        @for (ring of rings(); track ring.level) {
          <polygon class="ring" [attr.points]="ring.points" />
        }
        @for (spoke of spokes(); track $index) {
          <line
            class="spoke"
            [attr.x1]="centre.x"
            [attr.y1]="centre.y"
            [attr.x2]="spoke.x"
            [attr.y2]="spoke.y"
          />
        }
        @for (ring of rings(); track ring.level) {
          <text class="level" [attr.x]="centre.x + 4" [attr.y]="ring.top - 2">
            {{ ring.level }}
          </text>
        }
        @if (comparison(); as points) {
          <polygon class="series comparison" [attr.points]="points" />
        }
        <polygon class="series current" [attr.points]="current()" />
        @for (dot of dots(); track $index) {
          <circle class="dot" r="3" [attr.cx]="dot.x" [attr.cy]="dot.y" />
        }
        @for (name of names(); track $index) {
          <text
            class="axis-label"
            [attr.x]="name.x"
            [attr.y]="name.y"
            [attr.text-anchor]="name.anchor"
          >
            @for (line of name.lines; track $index) {
              <tspan [attr.x]="name.x" [attr.dy]="$first ? 0 : lineHeight">{{ line }}</tspan>
            }
          </text>
        }
      </svg>
      @if (comparison()) {
        <div class="legend">
          <span><i class="swatch current"></i>{{ seriesLabel() }}</span>
          <span><i class="swatch comparison"></i>{{ comparisonLabel() }}</span>
        </div>
      }
    }
    <div [class.visually-hidden]="drawable()">
      <table>
        <caption>
          {{
            label()
          }}
        </caption>
        <thead>
          <tr>
            <th scope="col">{{ axisLabel() }}</th>
            <th scope="col">{{ seriesLabel() }}</th>
            @if (comparison()) {
              <th scope="col">{{ comparisonLabel() }}</th>
            }
          </tr>
        </thead>
        <tbody>
          @for (axis of axes(); track axis.label) {
            <tr>
              <th scope="row">{{ axis.label }}</th>
              <td>{{ text(axis.value) }}</td>
              @if (comparison()) {
                <td>{{ text(axis.comparison) }}</td>
              }
            </tr>
          }
        </tbody>
      </table>
    </div>
  `,
  styles: `
    :host {
      display: block;
      min-width: 0;
    }

    svg {
      display: block;
      width: 100%;
      max-width: 480px;
      height: auto;
      margin: 0 auto;
    }

    .ring,
    .spoke {
      fill: none;
      stroke: var(--ov-border);
      stroke-width: 1;
    }

    .level {
      fill: var(--ov-muted);
      font-size: 10px;
    }

    .axis-label {
      fill: var(--ov-text);
      font-size: 11px;
    }

    .series {
      stroke-linejoin: round;
      stroke-width: 2;
    }

    .series.current {
      fill: var(--ov-navy);
      fill-opacity: 0.16;
      stroke: var(--ov-navy);
    }

    .series.comparison {
      fill: none;
      stroke: var(--ov-muted);
      stroke-dasharray: 5 4;
    }

    .dot {
      fill: var(--ov-navy);
      stroke: var(--ov-card);
      stroke-width: 1.5;
    }

    .legend {
      justify-content: center;
      margin-top: 4px;
    }

    .swatch.current {
      background: var(--ov-navy);
    }

    .swatch.comparison {
      height: 0;
      border-top: 2px dashed var(--ov-muted);
    }

    div:not(.visually-hidden) > table {
      width: 100%;
      font-size: 12.5px;

      caption {
        caption-side: top;
        color: var(--ov-muted);
      }

      th,
      td {
        padding: 3px 8px 3px 0;
        border-bottom: 1px solid var(--ov-border);
        text-align: left;
      }
    }
  `,
})
export class RadarChart {
  readonly axes = input.required<readonly RadarAxis[]>();
  readonly label = input.required<string>();
  readonly max = input(4);
  readonly axisLabel = input('Category');
  readonly seriesLabel = input('Current');
  readonly comparisonLabel = input('Comparison');

  protected readonly viewBox = `0 0 ${WIDTH} ${HEIGHT}`;
  protected readonly centre = CENTRE;
  protected readonly lineHeight = LINE_HEIGHT;
  protected readonly text = radarValue;

  protected readonly drawable = computed(() => this.axes().length >= 3);

  protected readonly rings = computed(() => {
    const count = this.axes().length;
    const max = this.max();
    return Array.from({ length: Math.max(1, Math.floor(max)) }, (_, index) => {
      const level = index + 1;
      return {
        level,
        points: radarPolygon(
          Array.from({ length: count }, () => level),
          max,
        ),
        top: rounded(CENTRE.y - (RADIUS * level) / max),
      };
    });
  });

  protected readonly spokes = computed(() =>
    this.axes().map((_, index) => radarPoint(index, this.axes().length, RADIUS)),
  );

  protected readonly current = computed(() =>
    radarPolygon(
      this.axes().map((axis) => axis.value),
      this.max(),
    ),
  );

  protected readonly comparison = computed(() =>
    this.axes().some((axis) => typeof axis.comparison === 'number')
      ? radarPolygon(
          this.axes().map((axis) => axis.comparison),
          this.max(),
        )
      : null,
  );

  protected readonly dots = computed(() =>
    this.axes()
      .map((axis, index) =>
        typeof axis.value === 'number'
          ? radarPoint(
              index,
              this.axes().length,
              RADIUS * Math.min(1, Math.max(0, axis.value / this.max())),
            )
          : null,
      )
      .filter((point): point is Point => point !== null),
  );

  protected readonly names = computed(() => {
    const count = this.axes().length;
    return this.axes().map((axis, index) => {
      const point = radarPoint(index, count, RADIUS + LABEL_GAP);
      const across = point.x - CENTRE.x;
      const down = point.y - CENTRE.y;
      const lines = wrapped(axis.label);
      const height = (lines.length - 1) * LINE_HEIGHT;
      return {
        lines,
        x: point.x,
        y: rounded(
          down < -RADIUS / 2
            ? point.y - height
            : down > RADIUS / 2
              ? point.y + LINE_HEIGHT * 0.7
              : point.y - height / 2 + 4,
        ),
        anchor: across > RADIUS / 5 ? 'start' : across < -RADIUS / 5 ? 'end' : 'middle',
      };
    });
  });
}
