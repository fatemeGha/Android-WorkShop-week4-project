# Scenario Card: Taxi Then Dinner

## Start
A group exists with three members: Sara, Ali, and Nima. There are no expenses.

## Actions

1. Create a group with Sara, Ali, and Nima.
2. Submit an incomplete expense and verify that validation errors are displayed and the receipt remains empty.
3. Add a taxi expense of 90,000 tomans, paid by Sara and shared equally by all three members.
4. Verify that the receipt shows a total of 90,000 tomans.
5. Verify that Ali owes Sara 30,000 tomans and Nima owes Sara 30,000 tomans.
6. Add a dinner expense of 60,000 tomans, paid by Ali and shared equally by all three members.
7. Verify that the receipt shows a total of 150,000 tomans.

## Expected Results

After the taxi expense:

- Total: 90,000 tomans
- Ali → Sara: 30,000 tomans
- Nima → Sara: 30,000 tomans

After the dinner expense:

- Total: 150,000 tomans
- Nima → Sara: 40,000 tomans
- Nima → Ali: 10,000 tomans

## Net Result

- Sara receives 40,000 tomans.
- Ali receives 10,000 tomans.
- Nima pays 50,000 tomans.