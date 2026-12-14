export interface PuneWardZone {
  wardName: string;
  center: [number, number];
  polygon: [number, number][];
}

export const PUNE_WARD_ZONES: PuneWardZone[] = [
  {
    wardName: 'Ward-01 Shivajinagar-Deccan',
    center: [18.522, 73.845],
    polygon: [
      [18.538, 73.828],
      [18.538, 73.868],
      [18.510, 73.868],
      [18.510, 73.828],
    ],
  },
  {
    wardName: 'Ward-04 Kothrud-Warje',
    center: [18.507, 73.805],
    polygon: [
      [18.526, 73.782],
      [18.526, 73.827],
      [18.485, 73.827],
      [18.485, 73.782],
    ],
  },
  {
    wardName: 'Ward-05 Baner-Aundh',
    center: [18.559, 73.792],
    polygon: [
      [18.582, 73.765],
      [18.582, 73.830],
      [18.539, 73.830],
      [18.539, 73.765],
    ],
  },
  {
    wardName: 'Ward-07 Viman Nagar-Kharadi',
    center: [18.564, 73.918],
    polygon: [
      [18.585, 73.885],
      [18.585, 73.952],
      [18.540, 73.952],
      [18.540, 73.885],
    ],
  },
  {
    wardName: 'Ward-08 Swargate-Katraj',
    center: [18.498, 73.858],
    polygon: [
      [18.509, 73.832],
      [18.509, 73.886],
      [18.462, 73.886],
      [18.462, 73.832],
    ],
  },
  {
    wardName: 'Ward-11 Hadapsar-Mundhwa',
    center: [18.514, 73.930],
    polygon: [
      [18.538, 73.892],
      [18.538, 73.962],
      [18.485, 73.962],
      [18.485, 73.892],
    ],
  },
];
